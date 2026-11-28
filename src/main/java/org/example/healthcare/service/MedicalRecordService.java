package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.ConsultationRequest;
import org.example.healthcare.dto.request.DiagnosisRequest;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.request.PrescriptionRequest;
import org.example.healthcare.dto.response.ConsultationResponse;
import org.example.healthcare.dto.response.DiagnosisResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.dto.response.PrescriptionResponse;
import org.example.healthcare.entity.Appointment;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.entity.Consultation;
import org.example.healthcare.entity.Diagnosis;
import org.example.healthcare.entity.Diagnosis.DiagnosisStatus;
import org.example.healthcare.entity.Prescription;
import org.example.healthcare.entity.Prescription.PrescriptionStatus;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.exception.GlobalExceptionHandler.DuplicateResourceException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.mapper.MedicalRecordMapper;
import org.example.healthcare.repository.ConsultationRepository;
import org.example.healthcare.repository.DiagnosisRepository;
import org.example.healthcare.repository.PrescriptionRepository;
import org.example.healthcare.security.AuthenticatedUser;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MedicalRecordService {

    static final Map<String, String> SORTABLE = Map.of("date", "consultationDate");

    private final ConsultationRepository consultationRepository;
    private final DiagnosisRepository diagnosisRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final AppointmentService appointmentService;
    private final PatientService patientService;
    private final MedicalRecordMapper mapper;
    private final Clock clock;

    @Transactional(rollbackFor = Exception.class)
    public ConsultationResponse createConsultation(ConsultationRequest request, AuthenticatedUser doctor) {
        Appointment appointment = appointmentService.findOrThrow(request.getAppointmentId());
        if (!appointment.getDoctor().getDoctorId().equals(doctor.doctorId())) {
            throw new AccessDeniedException("You can only record consultations for your own appointments");
        }
        if (consultationRepository.existsByAppointmentAppointmentId(appointment.getAppointmentId())) {
            throw new DuplicateResourceException("This appointment already has a consultation; add diagnoses or "
                    + "prescriptions to it instead");
        }
        if (appointment.getStatus() != AppointmentStatus.APPROVED) {
            throw new BusinessRuleException("Only APPROVED appointments can have a consultation (this one is "
                    + appointment.getStatus() + ")");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (appointment.getStartTime().toLocalDate().isAfter(now.toLocalDate())) {
            throw new BusinessRuleException("A consultation cannot be recorded before the day of the appointment");
        }

        Consultation consultation = new Consultation();
        consultation.setAppointment(appointment);
        consultation.setPatient(appointment.getPatient());
        consultation.setDoctor(appointment.getDoctor());
        consultation.setConsultationDate(now);
        consultation.setChiefComplaint(request.getChiefComplaint().trim());
        consultation.setClinicalNotes(request.getClinicalNotes());
        consultation.setPrivateNotes(request.getPrivateNotes());
        if (request.getDiagnoses() != null) {
            request.getDiagnoses().forEach(d -> consultation.addDiagnosis(newDiagnosis(d, now)));
        }
        if (request.getPrescriptions() != null) {
            request.getPrescriptions().forEach(p -> consultation.addPrescription(newPrescription(p, now)));
        }
        consultationRepository.save(consultation);
        appointmentService.markCompleted(appointment);
        return toResponse(consultation, consultation.getDiagnoses(), consultation.getPrescriptions(), doctor);
    }

    @Transactional(rollbackFor = Exception.class)
    public DiagnosisResponse addDiagnosis(Long consultationId, DiagnosisRequest request) {
        Consultation consultation = findOrThrow(consultationId);
        Diagnosis diagnosis = newDiagnosis(request, LocalDateTime.now(clock));
        consultation.addDiagnosis(diagnosis);
        return mapper.toResponse(diagnosisRepository.save(diagnosis));
    }

    @Transactional(rollbackFor = Exception.class)
    public PrescriptionResponse addPrescription(Long consultationId, PrescriptionRequest request) {
        Consultation consultation = findOrThrow(consultationId);
        Prescription prescription = newPrescription(request, LocalDateTime.now(clock));
        consultation.addPrescription(prescription);
        return mapper.toResponse(prescriptionRepository.save(prescription));
    }

    @Transactional(rollbackFor = Exception.class)
    public DiagnosisResponse resolveDiagnosis(Long diagnosisId) {
        Diagnosis diagnosis = diagnosisRepository.findById(diagnosisId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagnosis", diagnosisId));
        if (diagnosis.getStatus() == DiagnosisStatus.RESOLVED) {
            throw new BusinessRuleException("This diagnosis is already resolved");
        }
        diagnosis.setStatus(DiagnosisStatus.RESOLVED);
        diagnosis.setResolvedAt(LocalDateTime.now(clock));
        return mapper.toResponse(diagnosis);
    }

    @Transactional(rollbackFor = Exception.class)
    public PrescriptionResponse discontinuePrescription(Long prescriptionId, String reason) {
        Prescription prescription = prescriptionRepository.findById(prescriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Prescription", prescriptionId));
        if (prescription.getStatus() == PrescriptionStatus.DISCONTINUED) {
            throw new BusinessRuleException("This prescription is already discontinued");
        }
        prescription.setStatus(PrescriptionStatus.DISCONTINUED);
        prescription.setDiscontinuedAt(LocalDateTime.now(clock));
        prescription.setDiscontinuedReason(reason.trim());
        return mapper.toResponse(prescription);
    }

    public ConsultationResponse getConsultation(Long id, AuthenticatedUser viewer) {
        Consultation consultation = findOrThrow(id);
        return toResponse(consultation, consultation.getDiagnoses(), consultation.getPrescriptions(), viewer);
    }

    public PageResponse<ConsultationResponse> history(Long patientId, PageParams params, AuthenticatedUser viewer) {
        patientService.ensureExists(patientId);
        if (params.getSortBy() == null || params.getSortBy().isBlank()) {
            params.setSortBy("date");
            params.setDirection("desc");
        }
        Page<Consultation> page = consultationRepository.findByPatientPatientId(patientId,
                params.toPageable(SORTABLE, "date", "consultationId"));
        List<Long> ids = page.getContent().stream().map(Consultation::getConsultationId).toList();
        Map<Long, List<Diagnosis>> diagnoses = ids.isEmpty() ? Map.of()
                : diagnosisRepository.findByConsultationIds(ids).stream()
                .collect(Collectors.groupingBy(d -> d.getConsultation().getConsultationId()));
        Map<Long, List<Prescription>> prescriptions = ids.isEmpty() ? Map.of()
                : prescriptionRepository.findByConsultationIds(ids).stream()
                .collect(Collectors.groupingBy(p -> p.getConsultation().getConsultationId()));
        return PageResponse.from(page.map(c -> toResponse(c,
                diagnoses.getOrDefault(c.getConsultationId(), List.of()),
                prescriptions.getOrDefault(c.getConsultationId(), List.of()), viewer)));
    }

    private ConsultationResponse toResponse(Consultation consultation, List<Diagnosis> diagnoses,
                                            List<Prescription> prescriptions, AuthenticatedUser viewer) {
        ConsultationResponse response = mapper.toResponse(consultation);
        response.setDiagnoses(mapper.toDiagnosisResponses(diagnoses));
        response.setPrescriptions(mapper.toPrescriptionResponses(prescriptions));
        if (viewer.role() != Role.DOCTOR && viewer.role() != Role.ADMIN) {
            response.setPrivateNotes(null);
        }
        return response;
    }

    private Diagnosis newDiagnosis(DiagnosisRequest request, LocalDateTime now) {
        Diagnosis diagnosis = mapper.toEntity(request);
        diagnosis.setCode(request.getCode() == null ? null : request.getCode().trim().toUpperCase());
        diagnosis.setStatus(DiagnosisStatus.ACTIVE);
        diagnosis.setDiagnosedAt(now);
        return diagnosis;
    }

    private Prescription newPrescription(PrescriptionRequest request, LocalDateTime now) {
        Prescription prescription = mapper.toEntity(request);
        prescription.setStatus(PrescriptionStatus.ACTIVE);
        prescription.setPrescribedAt(now);
        return prescription;
    }

    private Consultation findOrThrow(Long id) {
        return consultationRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation", id));
    }
}
