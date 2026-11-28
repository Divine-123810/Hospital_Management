package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "An upcoming APPROVED appointment with the patient's contact details, for reminder calls/SMS")
public record AppointmentReminderResponse(Long appointmentId, LocalDateTime startTime, Long patientId, String patientNumber,
                                          String patientName, String patientPhone, String patientEmail,
                                          String doctorName, String departmentName) {
}
