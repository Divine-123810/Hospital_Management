package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Staff books (schedules) an appointment: it is APPROVED straight away")
public class AppointmentRequest {

    @Schema(example = "1")
    @NotNull(message = "Patient id is required")
    @Positive(message = "Patient id must be positive")
    private Long patientId;

    @Schema(example = "1")
    @NotNull(message = "Doctor id is required")
    @Positive(message = "Doctor id must be positive")
    private Long doctorId;

    @Schema(description = "30-minute slot inside the doctor's availability, on the hour or half-hour",
            example = "2026-12-07T10:00:00")
    @NotNull(message = "Start time is required")
    @Future(message = "Start time must be in the future")
    private LocalDateTime startTime;

    @Schema(example = "Blood pressure check-up")
    @Size(max = 255, message = "Reason must be at most 255 characters")
    private String reason;
}
