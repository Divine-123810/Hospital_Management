package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.Observation.ObservationType;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "A vital sign or nursing note")
public class ObservationRequest {

    @Schema(example = "BLOOD_PRESSURE")
    @NotNull(message = "Type is required")
    private ObservationType type;

    @Schema(example = "120/80")
    @NotBlank(message = "Value is required")
    @Size(max = 100, message = "Value must be at most 100 characters")
    private String value;

    @Schema(example = "mmHg")
    @Size(max = 20, message = "Unit must be at most 20 characters")
    private String unit;

    @Size(max = 1000, message = "Notes must be at most 1000 characters")
    private String notes;
}
