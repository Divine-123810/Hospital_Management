package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.Patient.Gender;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Doctor profile fields the doctor or an admin may change")
public class DoctorUpdateRequest {

    @NotBlank(message = "First name is required")
    @Size(min = 2, max = 50, message = "First name must be 2-50 characters")
    private String firstName;

    @NotBlank(message = "Last name is required")
    @Size(min = 2, max = 50, message = "Last name must be 2-50 characters")
    private String lastName;

    @NotBlank(message = "Phone is required")
    @Pattern(regexp = PasswordRules.PHONE, message = PasswordRules.PHONE_MESSAGE)
    private String phone;

    @NotNull(message = "Sex is required (MALE, FEMALE or OTHER)")
    private Gender sex;

    @NotBlank(message = "Specialization is required")
    @Size(max = 100, message = "Specialization must be at most 100 characters")
    private String specialization;

    @Size(max = 100, message = "Clinic must be at most 100 characters")
    private String clinic;
}
