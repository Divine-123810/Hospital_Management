package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.example.healthcare.entity.Patient.Gender;

@Data
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "password")
@Schema(description = "ADMIN registers a doctor: creates the doctor profile and the doctor's login")
public class DoctorRegistrationRequest {

    @Schema(example = "Alice")
    @NotBlank(message = "First name is required")
    @Size(min = 2, max = 50, message = "First name must be 2-50 characters")
    private String firstName;

    @Schema(example = "Mukamana")
    @NotBlank(message = "Last name is required")
    @Size(min = 2, max = 50, message = "Last name must be 2-50 characters")
    private String lastName;

    @Schema(example = "alice@hospital.local")
    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid address")
    @Size(max = 100, message = "Email must be at most 100 characters")
    private String email;

    @Schema(example = "Doctor@123")
    @NotBlank(message = "Password is required")
    @Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.MESSAGE)
    private String password;

    @Schema(example = "+250788123456")
    @NotBlank(message = "Phone is required")
    @Pattern(regexp = PasswordRules.PHONE, message = PasswordRules.PHONE_MESSAGE)
    private String phone;

    @NotNull(message = "Sex is required (MALE, FEMALE or OTHER)")
    private Gender sex;

    @Schema(example = "Cardiology")
    @NotBlank(message = "Specialization is required")
    @Size(max = 100, message = "Specialization must be at most 100 characters")
    private String specialization;

    @Schema(example = "Heart Clinic")
    @Size(max = 100, message = "Clinic must be at most 100 characters")
    private String clinic;

    @Schema(example = "MED-2026-0042")
    @NotBlank(message = "Licence number is required")
    @Pattern(regexp = "^[A-Za-z0-9-]{5,30}$", message = "Licence number must be 5-30 letters, digits or dashes")
    private String licenseNumber;

    @Schema(example = "1")
    @Positive(message = "Department id must be positive")
    private Long departmentId;
}
