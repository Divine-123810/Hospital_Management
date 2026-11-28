package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.Patient.Gender;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Patient demographics. Medical data is never part of this object: see /medical-history. "
        + "The national ID is never returned.")
public class PatientResponse {

    private Long patientId;
    @Schema(example = "PAT-2026-000001")
    private String patientNumber;
    private String fullName;
    private Gender gender;
    private LocalDate dateOfBirth;
    @Schema(description = "Calculated from the date of birth", example = "36")
    private Integer age;
    private String email;
    private String phone;
    private String address;
    private String bloodGroup;
    private String emergencyContactName;
    private String emergencyContactPhone;
    private Long primaryDoctorId;
    private String primaryDoctorName;
    @Schema(description = "true when the patient has a login")
    private boolean hasAccount;
    @Schema(description = "false while gender or date of birth is still missing (e.g. after Google sign-up)")
    private boolean profileComplete;
    private LocalDateTime createdAt;
}
