package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.example.healthcare.entity.AppUser.Role;

@Data
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "password")
@Schema(description = "Creates a staff account: ADMIN, NURSE or RECEPTIONIST (doctors use POST /api/doctors)")
public class StaffCreateRequest {

    @Schema(example = "Grace Uwase")
    @NotBlank(message = "Full name is required")
    @Size(min = 3, max = 101, message = "Full name must be 3-101 characters")
    private String fullName;

    @Schema(example = "grace@hospital.local")
    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid address")
    @Size(max = 100, message = "Email must be at most 100 characters")
    private String email;

    @Schema(example = "Nurse@1234")
    @NotBlank(message = "Password is required")
    @Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.MESSAGE)
    private String password;

    @Schema(example = "+250788000111")
    @Pattern(regexp = PasswordRules.PHONE, message = PasswordRules.PHONE_MESSAGE)
    private String phone;

    @Schema(description = "ADMIN, NURSE or RECEPTIONIST", example = "NURSE")
    @NotNull(message = "Role is required (ADMIN, NURSE or RECEPTIONIST)")
    private Role role;

    @Schema(description = "Required for NURSE, optional for RECEPTIONIST", example = "1")
    @Positive(message = "Department id must be positive")
    private Long departmentId;
}
