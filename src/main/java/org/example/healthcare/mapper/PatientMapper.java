package org.example.healthcare.mapper;

import org.example.healthcare.dto.request.PatientRegistrationRequest;
import org.example.healthcare.dto.request.PatientUpdateRequest;
import org.example.healthcare.dto.response.PatientResponse;
import org.example.healthcare.entity.Patient;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDate;
import java.time.Period;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PatientMapper {

    @Mapping(target = "patientId", ignore = true)
    @Mapping(target = "patientNumber", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "primaryDoctor", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(source = "fullName", target = "patientName")
    Patient toEntity(PatientRegistrationRequest request);

    @Mapping(source = "patientName", target = "fullName")
    @Mapping(source = "primaryDoctor.doctorId", target = "primaryDoctorId")
    @Mapping(source = "primaryDoctor.fullName", target = "primaryDoctorName")
    @Mapping(target = "age", expression = "java(ageOf(patient.getDateOfBirth()))")
    @Mapping(target = "hasAccount", expression = "java(patient.getUser() != null)")
    @Mapping(target = "profileComplete", expression = "java(patient.getGender() != null && patient.getDateOfBirth() != null)")
    PatientResponse toResponse(Patient patient);

    @Mapping(target = "patientId", ignore = true)
    @Mapping(target = "patientNumber", ignore = true)
    @Mapping(target = "email", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "primaryDoctor", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(source = "fullName", target = "patientName")
    void updateEntity(PatientUpdateRequest request, @MappingTarget Patient patient);

    default Integer ageOf(LocalDate dateOfBirth) {
        return dateOfBirth == null ? null : Period.between(dateOfBirth, LocalDate.now()).getYears();
    }
}
