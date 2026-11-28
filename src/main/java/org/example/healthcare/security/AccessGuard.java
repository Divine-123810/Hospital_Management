package org.example.healthcare.security;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.repository.AppointmentRepository;
import org.example.healthcare.repository.ConsultationRepository;
import org.example.healthcare.repository.DiagnosisRepository;
import org.example.healthcare.repository.ObservationRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.repository.PrescriptionRepository;
import org.example.healthcare.repository.WaitingListRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

@Component("access")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccessGuard {

    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;
    private final ConsultationRepository consultationRepository;
    private final DiagnosisRepository diagnosisRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final ObservationRepository observationRepository;
    private final WaitingListRepository waitingListRepository;

    public Optional<AuthenticatedUser> current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public AuthenticatedUser requireCurrent() {
        return current().orElseThrow(() -> new AccessDeniedException("Login required"));
    }

    private boolean is(Role role) {
        return current().map(u -> u.role() == role).orElse(false);
    }

    public boolean isUser(Long userId) {
        return current().map(u -> Objects.equals(u.userId(), userId)).orElse(false);
    }

    public boolean isDoctor(Long doctorId) {
        return current().map(u -> u.role() == Role.DOCTOR && Objects.equals(u.doctorId(), doctorId)).orElse(false);
    }

    public boolean isPatient(Long patientId) {
        return current().map(u -> u.role() == Role.PATIENT && Objects.equals(u.patientId(), patientId)).orElse(false);
    }

    public boolean isAssignedDoctorOf(Long patientId) {
        return current()
                .filter(u -> u.role() == Role.DOCTOR && u.doctorId() != null && patientId != null)
                .map(u -> patientRepository.isAssignedToDoctor(patientId, u.doctorId(),
                        AppointmentStatus.NOT_A_RELATIONSHIP))
                .orElse(false);
    }

    public boolean isAuthorizedNurseOf(Long patientId) {
        return current()
                .filter(u -> u.role() == Role.NURSE && u.departmentId() != null && patientId != null)
                .map(u -> patientRepository.isInDepartment(patientId, u.departmentId(),
                        AppointmentStatus.NOT_A_RELATIONSHIP))
                .orElse(false);
    }

    public boolean canViewPatient(Long patientId) {
        return is(Role.ADMIN) || is(Role.RECEPTIONIST) || isPatient(patientId)
                || isAssignedDoctorOf(patientId) || isAuthorizedNurseOf(patientId);
    }

    public boolean canViewMedicalRecords(Long patientId) {
        return is(Role.ADMIN) || isPatient(patientId) || isAssignedDoctorOf(patientId) || isAuthorizedNurseOf(patientId);
    }

    public boolean canRecordObservation(Long patientId) {
        return isAssignedDoctorOf(patientId) || isAuthorizedNurseOf(patientId);
    }

    public boolean isDoctorOfAppointment(Long appointmentId) {
        return current()
                .filter(u -> u.role() == Role.DOCTOR && u.doctorId() != null && appointmentId != null)
                .map(u -> appointmentRepository.existsByAppointmentIdAndDoctorDoctorId(appointmentId, u.doctorId()))
                .orElse(false);
    }

    public boolean isPatientOfAppointment(Long appointmentId) {
        return current()
                .filter(u -> u.role() == Role.PATIENT && u.patientId() != null && appointmentId != null)
                .map(u -> appointmentRepository.existsByAppointmentIdAndPatientPatientId(appointmentId, u.patientId()))
                .orElse(false);
    }

    public boolean isPartyToAppointment(Long appointmentId) {
        return isDoctorOfAppointment(appointmentId) || isPatientOfAppointment(appointmentId);
    }

    public boolean isConsultationDoctor(Long consultationId) {
        return current()
                .filter(u -> u.role() == Role.DOCTOR && u.doctorId() != null && consultationId != null)
                .map(u -> consultationRepository.existsByConsultationIdAndDoctorDoctorId(consultationId, u.doctorId()))
                .orElse(false);
    }

    public boolean canViewConsultation(Long consultationId) {
        return consultationRepository.findPatientIdById(consultationId)
                .map(this::canViewMedicalRecords)
                .orElse(is(Role.ADMIN));
    }

    public boolean isDiagnosisDoctor(Long diagnosisId) {
        return current()
                .filter(u -> u.role() == Role.DOCTOR && u.doctorId() != null)
                .flatMap(u -> diagnosisRepository.findDoctorIdById(diagnosisId).map(id -> id.equals(u.doctorId())))
                .orElse(false);
    }

    public boolean isPrescriptionDoctor(Long prescriptionId) {
        return current()
                .filter(u -> u.role() == Role.DOCTOR && u.doctorId() != null)
                .flatMap(u -> prescriptionRepository.findDoctorIdById(prescriptionId).map(id -> id.equals(u.doctorId())))
                .orElse(false);
    }

    public boolean canCorrectObservation(Long observationId) {
        return observationRepository.findPatientIdById(observationId)
                .map(this::canRecordObservation)
                .orElse(false);
    }

    public boolean isWaitingListOwner(Long entryId) {
        return current()
                .filter(u -> u.role() == Role.PATIENT && u.patientId() != null && entryId != null)
                .map(u -> waitingListRepository.existsByEntryIdAndPatientPatientId(entryId, u.patientId()))
                .orElse(false);
    }
}
