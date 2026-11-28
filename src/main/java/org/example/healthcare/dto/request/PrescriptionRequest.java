package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "A medication prescribed by the doctor")
public class PrescriptionRequest {

    @Schema(example = "Amlodipine")
    @NotBlank(message = "Medication name is required")
    @Size(max = 150, message = "Medication name must be at most 150 characters")
    private String medicationName;

    @Schema(example = "5 mg")
    @NotBlank(message = "Dosage is required")
    @Size(max = 50, message = "Dosage must be at most 50 characters")
    private String dosage;

    @Schema(example = "Once daily")
    @NotBlank(message = "Frequency is required")
    @Size(max = 50, message = "Frequency must be at most 50 characters")
    private String frequency;

    @Schema(example = "Oral")
    @Size(max = 30, message = "Route must be at most 30 characters")
    private String route;

    @Schema(example = "30")
    @NotNull(message = "Duration in days is required")
    @Min(value = 1, message = "Duration must be at least 1 day")
    @Max(value = 365, message = "Duration must be at most 365 days")
    private Integer durationDays;

    @Schema(example = "Take in the morning with water")
    @Size(max = 500, message = "Instructions must be at most 500 characters")
    private String instructions;
}
