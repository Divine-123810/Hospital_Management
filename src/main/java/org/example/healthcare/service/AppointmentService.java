package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.AppointmentRequest;
import org.example.healthcare.dto.request.AppointmentSelfRequest;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.request.RescheduleRequest;
import org.example.healthcare.dto.response.AppointmentResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.entity.Appointment;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.entity.Doctor;
import org.example.healthcare.entity.Patient;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.exception.GlobalExceptionHandler.AppointmentConflictException;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.mapper.AppointmentMapper;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.AppointmentRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.security.AuthenticatedUser;
import org.example.healthcare.dto.response.AppointmentReminderResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.springframework.transaction.annotation.Propagation.NESTED;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppointmentService {

    static final int SLOT_MINUTES = 30;
    private static final Long NO_EXCLUSION = 0L;

    static final Map<String, String> SORTABLE = Map.of(
            "startTime", "startTime",
            "status", "status",
            "doctor", "doctor.fullName",
            "patient", "patient.patientName",
            "createdAt", "createdAt");

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final AppUserRepository userRepository;
    private final AppointmentMapper appointmentMapper;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    @Transactional(rollbackFor = Exception.class)
    public AppointmentResponse request(AppointmentSelfRequest request, AuthenticatedUser patient) {
        if (patient.patientId() == null) {
            throw new BusinessRuleException("This account has no patient record");
        }
        return book(patient.patientId(), request.getDoctorId(), request.getStartTime(), request.getReason(),
                AppointmentStatus.REQUESTED, patient);
    }

    @Transactional(rollbackFor = Exception.class)
    public AppointmentResponse schedule(AppointmentRequest request, AuthenticatedUser actor) {
        return book(request.getPatientId(), request.getDoctorId(), request.getStartTime(), request.getReason(),
                AppointmentStatus.APPROVED, actor);
    }

    @Transactional(propagation = NESTED, rollbackFor = Exception.class)
    public AppointmentResponse scheduleWithSavepoint(AppointmentRequest request, AuthenticatedUser actor) {
        return schedule(request, actor);
    }

    public AppointmentResponse get(Long id) {
        return appointmentMapper.toResponse(findOrThrow(id));
    }

    public PageResponse<AppointmentResponse> list(Long doctorId, Long patientId, AppointmentStatus status,
                                                  LocalDateTime from, LocalDateTime to, PageParams params,
                                                  AuthenticatedUser viewer) {
        Long departmentId = null;
        if (viewer.role() == Role.DOCTOR) {
            doctorId = viewer.doctorId();
        } else if (viewer.role() == Role.PATIENT) {
            patientId = viewer.patientId();
        } else if (viewer.role() == Role.NURSE) {
            departmentId = viewer.departmentId() == null ? -1L : viewer.departmentId();
        }
        return search(doctorId, patientId, departmentId, status, from, to, params);
    }

    public PageResponse<AppointmentResponse> doctorSchedule(Long doctorId, LocalDateTime from, LocalDateTime to,
                                                            PageParams params) {
        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor", doctorId);
        }
        LocalDateTime start = from != null ? from : LocalDateTime.now(clock);
        return search(doctorId, null, null, null, start, to, params);
    }

    private PageResponse<AppointmentResponse> search(Long doctorId, Long patientId, Long departmentId,
                                                     AppointmentStatus status, LocalDateTime from, LocalDateTime to,
                                                     PageParams params) {
        Specification<Appointment> spec = (root, query, cb) -> cb.conjunction();
        if (doctorId != null) {
            Specification<Appointment> byDoctor = (root, query, cb) -> cb.equal(root.get("doctor").get("doctorId"), doctorId);
            spec = spec.and(byDoctor);
        }
        if (patientId != null) {
            Specification<Appointment> byPatient = (root, query, cb) -> cb.equal(root.get("patient").get("patientId"), patientId);
            spec = spec.and(byPatient);
        }
        if (departmentId != null) {
            Specification<Appointment> byDepartment = (root, query, cb) ->
                    cb.equal(root.get("doctor").get("department").get("departmentId"), departmentId);
            spec = spec.and(byDepartment);
        }
        if (status != null) {
            Specification<Appointment> byStatus = (root, query, cb) -> cb.equal(root.get("status"), status);
            spec = spec.and(byStatus);
        }
        if (from != null) {
            Specification<Appointment> notBefore = (root, query, cb) ->
                    cb.greaterThanOrEqualTo(root.<LocalDateTime>get("startTime"), from);
            spec = spec.and(notBefore);
        }
        if (to != null) {
            Specification<Appointment> notAfter = (root, query, cb) ->
                    cb.lessThanOrEqualTo(root.<LocalDateTime>get("startTime"), to);
            spec = spec.and(notAfter);
        }
        return PageResponse.from(appointmentRepository.findAll(spec, params.toPageable(SORTABLE, "startTime", "appointmentId"))
                .map(appointmentMapper::toResponse));
    }

    @Transactional(rollbackFor = Exception.class)
    public AppointmentResponse approve(Long id) {
        Appointment appointment = findOrThrow(id);
        requireFuture(appointment, "approved");
        transition(appointment, AppointmentStatus.APPROVED, null);
        return appointmentMapper.toResponse(appointment);
    }

    @Transactional(rollbackFor = Exception.class)
    public AppointmentResponse reject(Long id, String reason) {
        Appointment appointment = findOrThrow(id);
        transition(appointment, AppointmentStatus.REJECTED, reason);
        slotFreed(appointment.getDoctor().getDoctorId(), appointment.getStartTime());
        return appointmentMapper.toResponse(appointment);
    }

    @Transactional(rollbackFor = Exception.class)
    public AppointmentResponse cancel(Long id, String reason) {
        Appointment appointment = findOrThrow(id);
        requireFuture(appointment, "cancelled (mark it NO_SHOW instead)");
        transition(appointment, AppointmentStatus.CANCELLED, reason);
        slotFreed(appointment.getDoctor().getDoctorId(), appointment.getStartTime());
        return appointmentMapper.toResponse(appointment);
    }

    @Transactional(rollbackFor = Exception.class)
    public AppointmentResponse markNoShow(Long id) {
        Appointment appointment = findOrThrow(id);
        if (appointment.getStartTime().isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("An appointment can be marked NO_SHOW only after its start time");
        }
        transition(appointment, AppointmentStatus.NO_SHOW, null);
        return appointmentMapper.toResponse(appointment);
    }

    @Transactional(rollbackFor = Exception.class)
    public AppointmentResponse reschedule(Long id, RescheduleRequest request, AuthenticatedUser actor) {
        Appointment appointment = findOrThrow(id);
        if (!appointment.getStatus().isActive()) {
            throw new BusinessRuleException("Only REQUESTED or APPROVED appointments can be rescheduled (this one is "
                    + appointment.getStatus() + ")");
        }
        Doctor doctor = lockDoctor(appointment.getDoctor().getDoctorId());
        LocalDateTime previousStart = appointment.getStartTime();
        LocalDateTime start = request.getStartTime();
        LocalDateTime end = start.plusMinutes(SLOT_MINUTES);
        validateSlot(doctor, start, end);
        assertNoConflict(doctor.getDoctorId(), appointment.getPatient().getPatientId(), start, end,
                appointment.getAppointmentId());
        appointment.setStartTime(start);
        appointment.setEndTime(end);
        appointment.setStatusReason(request.getReason());
        appointment.setStatus(actor.role() == Role.PATIENT ? AppointmentStatus.REQUESTED : AppointmentStatus.APPROVED);
        if (!previousStart.equals(start)) {
            slotFreed(doctor.getDoctorId(), previousStart);
        }
        return appointmentMapper.toResponse(appointment);
    }

    @Transactional(rollbackFor = Exception.class)
    public AppointmentResponse bookFromWaitingList(Long patientId, Long doctorId, LocalDateTime start,
                                                   AuthenticatedUser actor) {
        return book(patientId, doctorId, start, "Booked from the waiting list", AppointmentStatus.APPROVED, actor);
    }

    public boolean isSlotTaken(Long doctorId, Long patientId, LocalDateTime start) {
        LocalDateTime end = start.plusMinutes(SLOT_MINUTES);
        return appointmentRepository.countDoctorOverlaps(doctorId, AppointmentStatus.ACTIVE, start, end, NO_EXCLUSION) > 0
                || appointmentRepository.countPatientOverlaps(patientId, AppointmentStatus.ACTIVE, start, end, NO_EXCLUSION) > 0;
    }

    public List<AppointmentReminderResponse> upcomingReminders(int withinHours) {
        LocalDateTime now = LocalDateTime.now(clock);
        return appointmentRepository.findUpcoming(now, now.plusHours(withinHours), AppointmentStatus.APPROVED).stream()
                .map(a -> new AppointmentReminderResponse(a.getAppointmentId(), a.getStartTime(),
                        a.getPatient().getPatientId(), a.getPatient().getPatientNumber(), a.getPatient().getPatientName(),
                        a.getPatient().getPhone(), a.getPatient().getEmail(), a.getDoctor().getFullName(),
                        a.getDoctor().getDepartment() == null ? null : a.getDoctor().getDepartment().getName()))
                .toList();
    }

    private void slotFreed(Long doctorId, LocalDateTime start) {
        if (start.isAfter(LocalDateTime.now(clock))) {
            events.publishEvent(new SlotFreedEvent(doctorId, start));
        }
    }

    public void markCompleted(Appointment appointment) {
        transition(appointment, AppointmentStatus.COMPLETED, null);
    }

    private AppointmentResponse book(Long patientId, Long doctorId, LocalDateTime start, String reason,
                                     AppointmentStatus status, AuthenticatedUser actor) {
        Doctor doctor = lockDoctor(doctorId);
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", patientId));
        LocalDateTime end = start.plusMinutes(SLOT_MINUTES);
        validateSlot(doctor, start, end);
        assertNoConflict(doctorId, patientId, start, end, NO_EXCLUSION);

        Appointment appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setStartTime(start);
        appointment.setEndTime(end);
        appointment.setReason(reason == null ? null : reason.trim());
        appointment.setStatus(status);
        appointment.setCreatedBy(userRepository.getReferenceById(actor.userId()));
        return appointmentMapper.toResponse(appointmentRepository.save(appointment));
    }

    private Doctor lockDoctor(Long doctorId) {
        Doctor doctor = doctorRepository.findByIdForUpdate(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", doctorId));
        if (!doctor.isActive() || !doctor.getUser().isEnabled()) {
            throw new BusinessRuleException("Doctor " + doctor.getFullName() + " is not taking appointments");
        }
        return doctor;
    }

    void validateSlot(Doctor doctor, LocalDateTime start, LocalDateTime end) {
        if (!start.isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("The appointment must be in the future");
        }
        if (start.getMinute() % SLOT_MINUTES != 0 || start.getSecond() != 0 || start.getNano() != 0) {
            throw new BusinessRuleException("Appointments start on the hour or half-hour");
        }
        if (!end.toLocalDate().equals(start.toLocalDate())) {
            throw new BusinessRuleException("The appointment must end on the same day");
        }
        if (doctor.getAvailability().isEmpty()) {
            throw new BusinessRuleException("Doctor " + doctor.getFullName() + " has no working hours set yet");
        }
        boolean insideWorkingHours = doctor.getAvailability().stream()
                .anyMatch(slot -> slot.covers(start.getDayOfWeek(), start.toLocalTime(), end.toLocalTime()));
        if (!insideWorkingHours) {
            throw new BusinessRuleException("Doctor " + doctor.getFullName() + " is not available on "
                    + start.getDayOfWeek() + " at " + start.toLocalTime() + " (see GET /api/doctors/"
                    + doctor.getDoctorId() + "/availability)");
        }
    }

    private void assertNoConflict(Long doctorId, Long patientId, LocalDateTime start, LocalDateTime end, Long excludeId) {
        if (appointmentRepository.countDoctorOverlaps(doctorId, AppointmentStatus.ACTIVE, start, end, excludeId) > 0) {
            throw new AppointmentConflictException("The doctor already has an appointment at " + start);
        }
        if (appointmentRepository.countPatientOverlaps(patientId, AppointmentStatus.ACTIVE, start, end, excludeId) > 0) {
            throw new AppointmentConflictException("The patient already has an appointment at " + start);
        }
    }

    private void requireFuture(Appointment appointment, String action) {
        if (!appointment.getStartTime().isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("This appointment's time has passed, so it cannot be " + action);
        }
    }

    private static void transition(Appointment appointment, AppointmentStatus next, String reason) {
        if (!appointment.getStatus().canTransitionTo(next)) {
            throw new BusinessRuleException("Cannot change an appointment from " + appointment.getStatus() + " to " + next);
        }
        appointment.setStatus(next);
        if (reason != null) {
            appointment.setStatusReason(reason.trim());
        }
    }

    public Appointment findOrThrow(Long id) {
        return appointmentRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
    }

    public record SlotFreedEvent(Long doctorId, LocalDateTime startTime) {
    }
}
