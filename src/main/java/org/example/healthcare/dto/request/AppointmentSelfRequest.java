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
@Schema(description = "A patient requests an appointment for himself/herself; it waits as REQUESTED until approved")
public class AppointmentSelfRequest {

    @Schema(example = "1")
    @NotNull(message = "Doctor id is required")
    @Positive(message = "Doctor id must be positive")
    private Long doctorId;

    @Schema(example = "2026-12-07T10:00:00")
    @NotNull(message = "Start time is required")
    @Future(message = "Start time must be in the future")
    private LocalDateTime startTime;

    @Schema(example = "Chest pain when climbing stairs")
    @NotBlank(message = "Please describe the reason for the visit")
    @Size(max = 255, message = "Reason must be at most 255 characters")
    private String reason;
}
