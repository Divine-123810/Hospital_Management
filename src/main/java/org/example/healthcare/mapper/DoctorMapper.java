package org.example.healthcare.mapper;

import org.example.healthcare.dto.request.AvailabilitySlotRequest;
import org.example.healthcare.dto.request.DoctorRegistrationRequest;
import org.example.healthcare.dto.request.DoctorUpdateRequest;
import org.example.healthcare.dto.response.AvailabilitySlotResponse;
import org.example.healthcare.dto.response.DoctorResponse;
import org.example.healthcare.entity.Doctor;
import org.example.healthcare.entity.DoctorAvailability;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface DoctorMapper {

    @Mapping(target = "doctorId", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "department", ignore = true)
    @Mapping(target = "fullName", expression = "java(fullName(request.getFirstName(), request.getLastName()))")
    @Mapping(source = "sex", target = "gender")
    @Mapping(target = "email", expression = "java(request.getEmail().trim().toLowerCase())")
    @Mapping(target = "licenseNumber", expression = "java(request.getLicenseNumber().trim().toUpperCase())")
    Doctor toEntity(DoctorRegistrationRequest request);

    @Mapping(source = "department.departmentId", target = "departmentId")
    @Mapping(source = "department.name", target = "departmentName")
    DoctorResponse toResponse(Doctor doctor);

    @Mapping(target = "doctorId", ignore = true)
    @Mapping(target = "user", ignore = true)
    @Mapping(target = "department", ignore = true)
    @Mapping(target = "email", ignore = true)
    @Mapping(target = "licenseNumber", ignore = true)
    @Mapping(target = "fullName", expression = "java(fullName(request.getFirstName(), request.getLastName()))")
    @Mapping(source = "sex", target = "gender")
    void updateEntity(DoctorUpdateRequest request, @MappingTarget Doctor doctor);

    @Mapping(target = "availabilityId", ignore = true)
    @Mapping(target = "doctor", ignore = true)
    DoctorAvailability toSlot(AvailabilitySlotRequest request);

    AvailabilitySlotResponse toSlotResponse(DoctorAvailability slot);

    List<AvailabilitySlotResponse> toSlotResponses(List<DoctorAvailability> slots);

    default String fullName(String firstName, String lastName) {
        return firstName.trim() + " " + lastName.trim();
    }
}
