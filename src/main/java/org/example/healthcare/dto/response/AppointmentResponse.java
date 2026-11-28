package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.Appointment.AppointmentStatus;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AppointmentResponse {

    private Long appointmentId;
    private Long patientId;
    private String patientNumber;
    private String patientName;
    private Long doctorId;
    private String doctorName;
    private String departmentName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String reason;
    private AppointmentStatus status;
    @Schema(description = "Why it was rejected, cancelled or rescheduled")
    private String statusReason;
    private LocalDateTime createdAt;
}
