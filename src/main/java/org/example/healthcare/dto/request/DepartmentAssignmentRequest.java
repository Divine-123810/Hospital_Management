package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Department to assign the doctor to")
public class DepartmentAssignmentRequest {

    @Schema(example = "1")
    @NotNull(message = "Department id is required")
    @Positive(message = "Department id must be positive")
    private Long departmentId;
}
