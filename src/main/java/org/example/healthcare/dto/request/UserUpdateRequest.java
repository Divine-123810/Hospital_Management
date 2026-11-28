package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Admin update of a user's information")
public class UserUpdateRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 3, max = 101, message = "Full name must be 3-101 characters")
    private String fullName;

    @Pattern(regexp = PasswordRules.PHONE, message = PasswordRules.PHONE_MESSAGE)
    private String phone;

    @Schema(description = "Department of a NURSE or RECEPTIONIST; ignored for other roles", example = "1")
    @Positive(message = "Department id must be positive")
    private Long departmentId;
}
