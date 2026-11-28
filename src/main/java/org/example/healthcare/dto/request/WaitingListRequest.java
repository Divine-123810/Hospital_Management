package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Join a doctor's waiting list. A PATIENT always joins for himself/herself; staff send patientId.")
public class WaitingListRequest {

    @Schema(description = "Required for ADMIN/RECEPTIONIST, ignored for a PATIENT", example = "1")
    @Positive(message = "Patient id must be positive")
    private Long patientId;

    @Schema(example = "1")
    @NotNull(message = "Doctor id is required")
    @Positive(message = "Doctor id must be positive")
    private Long doctorId;

    @Schema(description = "Only offer slots on this day (empty = any day)", example = "2026-12-07")
    @FutureOrPresent(message = "Preferred date cannot be in the past")
    private LocalDate preferredDate;

    @Size(max = 255, message = "Notes must be at most 255 characters")
    private String notes;
}
