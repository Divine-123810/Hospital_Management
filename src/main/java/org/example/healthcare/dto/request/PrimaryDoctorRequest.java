package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Doctor to assign as the patient's primary doctor; null removes the assignment")
public class PrimaryDoctorRequest {

    @Schema(example = "1")
    @Positive(message = "Doctor id must be positive")
    private Long doctorId;
}
