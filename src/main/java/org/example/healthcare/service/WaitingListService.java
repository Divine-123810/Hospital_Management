package org.example.healthcare.service;

import lombok.extern.slf4j.Slf4j;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.request.WaitingListRequest;
import org.example.healthcare.dto.response.AppointmentResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.dto.response.WaitingListResponse;
import org.example.healthcare.entity.*;
import org.example.healthcare.exception.GlobalExceptionHandler.BadRequestException;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.exception.GlobalExceptionHandler.DuplicateResourceException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.repository.AppointmentRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.repository.WaitingListRepository;
import org.example.healthcare.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.entity.WaitingListEntry.WaitingListStatus;
import org.example.healthcare.service.AppointmentService.SlotFreedEvent;

@Slf4j
@Service
@Transactional(readOnly = true)
public class WaitingListService {

    static final Map<String, String> SORTABLE = Map.of("createdAt", "createdAt", "status", "status");
    private static final EnumSet<WaitingListStatus> OPEN = EnumSet.of(WaitingListStatus.WAITING, WaitingListStatus.OFFERED);

    private final WaitingListRepository waitingListRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final AppointmentService appointmentService;
    private final Clock clock;
    private final Duration offerValidity;

    public WaitingListService(WaitingListRepository waitingListRepository, PatientRepository patientRepository,
                              DoctorRepository doctorRepository, AppointmentRepository appointmentRepository,
                              AppointmentService appointmentService, Clock clock,
                              @Value("${app.waiting-list.offer-hours:2}") long offerHours) {
        this.waitingListRepository = waitingListRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.appointmentService = appointmentService;
        this.clock = clock;
        this.offerValidity = Duration.ofHours(offerHours);
    }

    @Transactional(rollbackFor = Exception.class)
    public WaitingListResponse join(WaitingListRequest request, AuthenticatedUser actor) {
        Long patientId = actor.role() == Role.PATIENT ? actor.patientId() : request.getPatientId();
        if (patientId == null) {
            throw new BadRequestException("patientId is required");
        }
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", patientId));
        Doctor doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", request.getDoctorId()));
        if (!doctor.isActive()) {
            throw new BusinessRuleException("Doctor " + doctor.getFullName() + " is not taking appointments");
        }
        if (waitingListRepository.existsByPatientPatientIdAndDoctorDoctorIdAndStatusIn(patientId, doctor.getDoctorId(), OPEN)) {
            throw new DuplicateResourceException("The patient is already on this doctor's waiting list");
        }
        WaitingListEntry entry = new WaitingListEntry();
        entry.setPatient(patient);
        entry.setDoctor(doctor);
        entry.setPreferredDate(request.getPreferredDate());
        entry.setNotes(request.getNotes());
        entry.setStatus(WaitingListStatus.WAITING);
        return WaitingListResponse.from(waitingListRepository.save(entry), null);
    }

    public PageResponse<WaitingListResponse> list(Long doctorId, Long patientId, WaitingListStatus status,
                                                  PageParams params, AuthenticatedUser viewer) {
        Long doctorFilter = viewer.role() == Role.DOCTOR ? viewer.doctorId() : doctorId;
        Long patientFilter = viewer.role() == Role.PATIENT ? viewer.patientId() : patientId;
        Specification<WaitingListEntry> spec = (root, query, cb) -> cb.conjunction();
        if (doctorFilter != null) {
            Specification<WaitingListEntry> byDoctor = (root, query, cb) -> cb.equal(root.get("doctor").get("doctorId"), doctorFilter);
            spec = spec.and(byDoctor);
        }
        if (patientFilter != null) {
            Specification<WaitingListEntry> byPatient = (root, query, cb) -> cb.equal(root.get("patient").get("patientId"), patientFilter);
            spec = spec.and(byPatient);
        }
        if (status != null) {
            Specification<WaitingListEntry> byStatus = (root, query, cb) -> cb.equal(root.get("status"), status);
            spec = spec.and(byStatus);
        }
        return PageResponse.from(waitingListRepository.findAll(spec, params.toPageable(SORTABLE, "createdAt", "entryId"))
                .map(e -> WaitingListResponse.from(e, null)));
    }

    @Transactional(rollbackFor = Exception.class)
    public WaitingListResponse accept(Long entryId, AuthenticatedUser actor) {
        WaitingListEntry entry = findOrThrow(entryId);
        if (entry.getStatus() != WaitingListStatus.OFFERED) {
            throw new BusinessRuleException("There is no open offer on this entry (status " + entry.getStatus() + ")");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime start = entry.getOfferedStartTime();
        Long doctorId = entry.getDoctor().getDoctorId();
        if (!entry.getOfferExpiresAt().isAfter(now) || !start.isAfter(now)) {
            backToWaiting(entry);
            offerSlot(doctorId, start, entry.getEntryId());
            return WaitingListResponse.from(entry, "The offer had expired; you are still on the waiting list");
        }
        if (appointmentService.isSlotTaken(doctorId, entry.getPatient().getPatientId(), start)) {
            backToWaiting(entry);
            return WaitingListResponse.from(entry, "The slot is no longer available; you are still on the waiting list");
        }
        AppointmentResponse booked = appointmentService.bookFromWaitingList(
                entry.getPatient().getPatientId(), doctorId, start, actor);
        entry.setAppointment(appointmentRepository.getReferenceById(booked.getAppointmentId()));
        entry.setStatus(WaitingListStatus.BOOKED);
        entry.setOfferExpiresAt(null);
        return WaitingListResponse.from(entry, "Appointment booked for " + start);
    }

    @Transactional(rollbackFor = Exception.class)
    public WaitingListResponse decline(Long entryId) {
        WaitingListEntry entry = findOrThrow(entryId);
        if (entry.getStatus() != WaitingListStatus.OFFERED) {
            throw new BusinessRuleException("There is no open offer on this entry (status " + entry.getStatus() + ")");
        }
        LocalDateTime start = entry.getOfferedStartTime();
        backToWaiting(entry);
        offerSlot(entry.getDoctor().getDoctorId(), start, entry.getEntryId());
        return WaitingListResponse.from(entry, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public WaitingListResponse leave(Long entryId) {
        WaitingListEntry entry = findOrThrow(entryId);
        if (!OPEN.contains(entry.getStatus())) {
            throw new BusinessRuleException("This entry is already " + entry.getStatus());
        }
        LocalDateTime offered = entry.getStatus() == WaitingListStatus.OFFERED ? entry.getOfferedStartTime() : null;
        entry.setStatus(WaitingListStatus.CANCELLED);
        entry.clearOffer();
        if (offered != null) {
            offerSlot(entry.getDoctor().getDoctorId(), offered, entry.getEntryId());
        }
        return WaitingListResponse.from(entry, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public int expireOffers(LocalDateTime now) {
        List<WaitingListEntry> expired = waitingListRepository.findExpiredOffers(now, WaitingListStatus.OFFERED);
        for (WaitingListEntry entry : expired) {
            LocalDateTime start = entry.getOfferedStartTime();
            backToWaiting(entry);
            offerSlot(entry.getDoctor().getDoctorId(), start, entry.getEntryId());
        }
        return expired.size();
    }

    @EventListener
    public void onSlotFreed(SlotFreedEvent event) {
        try {
            offerSlot(event.doctorId(), event.startTime(), null);
        } catch (RuntimeException e) {
            log.warn("Could not offer freed slot {} of doctor {}: {}", event.startTime(), event.doctorId(), e.getMessage());
        }
    }

    boolean offerSlot(Long doctorId, LocalDateTime start, Long excludeEntryId) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (!start.isAfter(now)
                || waitingListRepository.existsByDoctorDoctorIdAndOfferedStartTimeAndStatus(doctorId, start, WaitingListStatus.OFFERED)) {
            return false;
        }
        LocalDate day = start.toLocalDate();
        LocalDateTime end = start.plusMinutes(AppointmentService.SLOT_MINUTES);
        for (WaitingListEntry candidate : waitingListRepository.findCandidates(doctorId, day,
                excludeEntryId == null ? 0L : excludeEntryId, WaitingListStatus.WAITING)) {
            boolean patientBusy = appointmentRepository.countPatientOverlaps(candidate.getPatient().getPatientId(),
                    AppointmentStatus.ACTIVE, start, end, 0L) > 0;
            if (!patientBusy) {
                candidate.setStatus(WaitingListStatus.OFFERED);
                candidate.setOfferedStartTime(start);
                LocalDateTime deadline = now.plus(offerValidity);
                candidate.setOfferExpiresAt(deadline.isBefore(start) ? deadline : start);
                log.info("Offered slot {} of doctor {} to waiting-list entry {}", start, doctorId, candidate.getEntryId());
                return true;
            }
        }
        return false;
    }

    private static void backToWaiting(WaitingListEntry entry) {
        entry.setStatus(WaitingListStatus.WAITING);
        entry.clearOffer();
    }

    private WaitingListEntry findOrThrow(Long id) {
        return waitingListRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Waiting list entry", id));
    }
}
