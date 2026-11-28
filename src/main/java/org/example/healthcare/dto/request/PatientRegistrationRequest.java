package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.example.healthcare.entity.Patient.Gender;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "password")
@Schema(description = "Form a receptionist or admin fills in to register a patient")
public class PatientRegistrationRequest {

    @Schema(example = "John Doe")
    @NotBlank(message = "Full name is required")
    @Size(min = 3, max = 101, message = "Full name must be 3-101 characters")
    private String fullName;

    @NotNull(message = "Gender is required (MALE, FEMALE or OTHER)")
    private Gender gender;

    @Schema(example = "1990-05-17")
    @NotNull(message = "Date of birth is required")
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    @Schema(example = "john.doe@mail.com")
    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid address")
    @Size(max = 100, message = "Email must be at most 100 characters")
    private String email;

    @Schema(example = "+250788123456")
    @Pattern(regexp = PasswordRules.PHONE, message = PasswordRules.PHONE_MESSAGE)
    private String phone;

    @Schema(example = "1199080012345678")
    @NotBlank(message = "National ID is required")
    @Pattern(regexp = "^[0-9]{16}$", message = "National ID must be exactly 16 digits")
    private String nationalId;

    @Size(max = 255, message = "Address must be at most 255 characters")
    private String address;

    @Schema(example = "O+")
    @Pattern(regexp = "^(A|B|AB|O)[+-]$", message = "Blood group must be A+, A-, B+, B-, AB+, AB-, O+ or O-")
    private String bloodGroup;

    @Size(max = 101, message = "Emergency contact name must be at most 101 characters")
    private String emergencyContactName;

    @Pattern(regexp = PasswordRules.PHONE, message = PasswordRules.PHONE_MESSAGE)
    private String emergencyContactPhone;

    @Schema(description = "Assigned (primary) doctor, optional", example = "1")
    @Positive(message = "Doctor id must be positive")
    private Long primaryDoctorId;

    @Schema(description = "Optional: give the patient a login straight away (email above is the username)",
            example = "Patient@123")
    @Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.MESSAGE)
    private String password;
}
