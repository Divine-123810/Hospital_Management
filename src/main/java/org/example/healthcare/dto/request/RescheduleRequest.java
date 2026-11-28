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
@Schema(description = "New time for a REQUESTED or APPROVED appointment")
public class RescheduleRequest {

    @Schema(example = "2026-12-08T09:30:00")
    @NotNull(message = "New start time is required")
    @Future(message = "New start time must be in the future")
    private LocalDateTime startTime;

    @Schema(example = "Doctor attending a conference")
    @Size(max = 255, message = "Reason must be at most 255 characters")
    private String reason;
}
