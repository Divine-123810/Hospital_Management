package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Create or update a department")
public class DepartmentRequest {

    @Schema(example = "Cardiology")
    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 100, message = "Name must be 2-100 characters")
    private String name;

    @Schema(example = "Heart and blood vessel care")
    @Size(max = 500, message = "Description must be at most 500 characters")
    private String description;

    @Schema(example = "Block B, 2nd floor")
    @Size(max = 150, message = "Location must be at most 150 characters")
    private String location;
}
