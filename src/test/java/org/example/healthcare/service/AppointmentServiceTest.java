package org.example.healthcare.service;

import org.example.healthcare.dto.request.AppointmentRequest;
import org.example.healthcare.dto.request.RescheduleRequest;
import org.example.healthcare.dto.response.AppointmentResponse;
import org.example.healthcare.entity.*;
import org.example.healthcare.exception.GlobalExceptionHandler.AppointmentConflictException;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.mapper.AppointmentMapper;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.AppointmentRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.*;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.service.AppointmentService.SlotFreedEvent;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2031, 1, 6, 7, 0);
    private static final LocalDateTime TEN_AM = NOW.withHour(10);

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private DoctorRepository doctorRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private AppUserRepository userRepository;
    @Mock private ApplicationEventPublisher events;

    private AppointmentService service;
    private Doctor doctor;
    private Patient patient;
    private final AuthenticatedUser receptionist = user(9L, Role.RECEPTIONIST, null);
    private final AuthenticatedUser patientUser = user(10L, Role.PATIENT, 2L);

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new AppointmentService(appointmentRepository, doctorRepository, patientRepository, userRepository,
                Mappers.getMapper(AppointmentMapper.class), clock, events);

        AppUser doctorAccount = new AppUser();
        doctorAccount.setEnabled(true);
        doctor = new Doctor();
        doctor.setDoctorId(1L);
        doctor.setFullName("Dr Alice");
        doctor.setActive(true);
        doctor.setUser(doctorAccount);
        doctor.getAvailability().add(new DoctorAvailability(1L, doctor, DayOfWeek.MONDAY,
                LocalTime.of(8, 0), LocalTime.of(12, 0)));

        patient = new Patient();
        patient.setPatientId(2L);
        patient.setPatientName("John Doe");
    }

    @Test
    void schedule_insideWorkingHours_isApproved_withA30MinuteSlot() {
        stubDoctorAndPatient();
        when(appointmentRepository.countDoctorOverlaps(eq(1L), any(), any(), any(), any())).thenReturn(0L);
        when(appointmentRepository.countPatientOverlaps(eq(2L), any(), any(), any(), any())).thenReturn(0L);
        when(userRepository.getReferenceById(9L)).thenReturn(new AppUser());
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponse response = service.schedule(new AppointmentRequest(2L, 1L, TEN_AM, " Check-up "), receptionist);

        assertThat(response.getStatus()).isEqualTo(AppointmentStatus.APPROVED);
        assertThat(response.getEndTime()).isEqualTo(TEN_AM.plusMinutes(30));
        assertThat(response.getReason()).isEqualTo("Check-up");
    }

    @Test
    void outsideTheDoctorsWorkingHours_isRefused() {
        stubDoctorAndPatient();
        assertThatThrownBy(() -> service.schedule(new AppointmentRequest(2L, 1L, NOW.withHour(14), null), receptionist))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not available");
    }

    @Test
    void notOnTheHourOrHalfHour_isRefused() {
        stubDoctorAndPatient();
        assertThatThrownBy(() -> service.schedule(new AppointmentRequest(2L, 1L, TEN_AM.withMinute(15), null), receptionist))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("half-hour");
    }

    @Test
    void doctorAlreadyBooked_isAConflict() {
        stubDoctorAndPatient();
        when(appointmentRepository.countDoctorOverlaps(eq(1L), any(), any(), any(), any())).thenReturn(1L);
        assertThatThrownBy(() -> service.schedule(new AppointmentRequest(2L, 1L, TEN_AM, null), receptionist))
                .isInstanceOf(AppointmentConflictException.class);
    }

    @Test
    void inactiveDoctor_takesNoAppointments() {
        doctor.setActive(false);
        when(doctorRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(doctor));
        assertThatThrownBy(() -> service.schedule(new AppointmentRequest(2L, 1L, TEN_AM, null), receptionist))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void patientReschedule_goesBackToRequested() {
        Appointment appointment = appointment(AppointmentStatus.APPROVED, TEN_AM);
        when(appointmentRepository.findWithDetailsById(5L)).thenReturn(Optional.of(appointment));
        when(doctorRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(doctor));
        when(appointmentRepository.countDoctorOverlaps(eq(1L), any(), any(), any(), eq(5L))).thenReturn(0L);
        when(appointmentRepository.countPatientOverlaps(eq(2L), any(), any(), any(), eq(5L))).thenReturn(0L);

        AppointmentResponse response = service.reschedule(5L, new RescheduleRequest(TEN_AM.plusHours(1), "Exam"), patientUser);

        assertThat(response.getStatus()).isEqualTo(AppointmentStatus.REQUESTED);
        assertThat(response.getStartTime()).isEqualTo(TEN_AM.plusHours(1));

        verify(events).publishEvent(new SlotFreedEvent(1L, TEN_AM));
    }

    @Test
    void pastAppointment_cannotBeCancelled() {
        when(appointmentRepository.findWithDetailsById(5L))
                .thenReturn(Optional.of(appointment(AppointmentStatus.APPROVED, NOW.minusHours(1))));
        assertThatThrownBy(() -> service.cancel(5L, "Too late"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("passed");
    }

    @Test
    void approvedAppointment_cannotBeRejected() {
        when(appointmentRepository.findWithDetailsById(5L))
                .thenReturn(Optional.of(appointment(AppointmentStatus.APPROVED, TEN_AM)));
        assertThatThrownBy(() -> service.reject(5L, "No"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("APPROVED to REJECTED");
    }

    private void stubDoctorAndPatient() {
        when(doctorRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(doctor));
        when(patientRepository.findById(2L)).thenReturn(Optional.of(patient));
    }

    private Appointment appointment(AppointmentStatus status, LocalDateTime start) {
        Appointment appointment = new Appointment();
        appointment.setAppointmentId(5L);
        appointment.setDoctor(doctor);
        appointment.setPatient(patient);
        appointment.setStartTime(start);
        appointment.setEndTime(start.plusMinutes(30));
        appointment.setStatus(status);
        return appointment;
    }

    private static AuthenticatedUser user(Long id, Role role, Long patientId) {
        return new AuthenticatedUser(id, "User " + id, "u" + id + "@mail.com", null, role, true,
                null, patientId, null, Map.of());
    }
}
