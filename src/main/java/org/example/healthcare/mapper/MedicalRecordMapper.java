package org.example.healthcare.mapper;

import org.example.healthcare.dto.request.DiagnosisRequest;
import org.example.healthcare.dto.request.ObservationRequest;
import org.example.healthcare.dto.request.PrescriptionRequest;
import org.example.healthcare.dto.response.ConsultationResponse;
import org.example.healthcare.dto.response.DiagnosisResponse;
import org.example.healthcare.dto.response.ObservationResponse;
import org.example.healthcare.dto.response.PrescriptionResponse;
import org.example.healthcare.entity.Consultation;
import org.example.healthcare.entity.Diagnosis;
import org.example.healthcare.entity.Observation;
import org.example.healthcare.entity.Prescription;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface MedicalRecordMapper {

    @Mapping(target = "diagnosisId", ignore = true)
    @Mapping(target = "consultation", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "diagnosedAt", ignore = true)
    @Mapping(target = "resolvedAt", ignore = true)
    Diagnosis toEntity(DiagnosisRequest request);

    @Mapping(target = "prescriptionId", ignore = true)
    @Mapping(target = "consultation", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "prescribedAt", ignore = true)
    @Mapping(target = "discontinuedAt", ignore = true)
    @Mapping(target = "discontinuedReason", ignore = true)
    Prescription toEntity(PrescriptionRequest request);

    @Mapping(target = "observationId", ignore = true)
    @Mapping(target = "patient", ignore = true)
    @Mapping(target = "recordedBy", ignore = true)
    @Mapping(target = "recordedAt", ignore = true)
    @Mapping(target = "superseded", ignore = true)
    @Mapping(target = "supersedes", ignore = true)
    Observation toEntity(ObservationRequest request);

    @Mapping(source = "consultation.consultationId", target = "consultationId")
    DiagnosisResponse toResponse(Diagnosis diagnosis);

    @Mapping(source = "consultation.consultationId", target = "consultationId")
    PrescriptionResponse toResponse(Prescription prescription);

    List<DiagnosisResponse> toDiagnosisResponses(List<Diagnosis> diagnoses);

    List<PrescriptionResponse> toPrescriptionResponses(List<Prescription> prescriptions);

    @Mapping(source = "appointment.appointmentId", target = "appointmentId")
    @Mapping(source = "patient.patientId", target = "patientId")
    @Mapping(source = "patient.patientName", target = "patientName")
    @Mapping(source = "doctor.doctorId", target = "doctorId")
    @Mapping(source = "doctor.fullName", target = "doctorName")
    @Mapping(target = "diagnoses", ignore = true)
    @Mapping(target = "prescriptions", ignore = true)
    ConsultationResponse toResponse(Consultation consultation);

    @Mapping(source = "patient.patientId", target = "patientId")
    @Mapping(source = "recordedBy.userId", target = "recordedById")
    @Mapping(source = "recordedBy.fullName", target = "recordedByName")
    @Mapping(source = "recordedBy.role", target = "recordedByRole")
    @Mapping(source = "supersedes.observationId", target = "supersedesId")
    ObservationResponse toResponse(Observation observation);
}
