package org.example.healthcare.mapper;

import org.example.healthcare.dto.response.AppointmentResponse;
import org.example.healthcare.entity.Appointment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface AppointmentMapper {

    @Mapping(source = "patient.patientId", target = "patientId")
    @Mapping(source = "patient.patientNumber", target = "patientNumber")
    @Mapping(source = "patient.patientName", target = "patientName")
    @Mapping(source = "doctor.doctorId", target = "doctorId")
    @Mapping(source = "doctor.fullName", target = "doctorName")
    @Mapping(source = "doctor.department.name", target = "departmentName")
    AppointmentResponse toResponse(Appointment appointment);
}
