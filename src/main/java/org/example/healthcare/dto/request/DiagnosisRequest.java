package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.Diagnosis.DiagnosisSeverity;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "A diagnosis recorded by the doctor")
public class DiagnosisRequest {

    @Schema(description = "ICD-10 code (optional)", example = "I10")
    @Pattern(regexp = "^[A-Z][0-9]{2}(\\.[0-9A-Z]{1,4})?$", message = "Code must be an ICD-10 code such as I10 or E11.9")
    private String code;

    @Schema(example = "Essential (primary) hypertension")
    @NotBlank(message = "Description is required")
    @Size(max = 500, message = "Description must be at most 500 characters")
    private String description;

    @Schema(example = "MODERATE")
    private DiagnosisSeverity severity;

    @Size(max = 1000, message = "Notes must be at most 1000 characters")
    private String notes;
}
