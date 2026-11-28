package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.Patient.Gender;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Public details of a doctor")
public class DoctorResponse {

    private Long doctorId;
    private String fullName;
    private String email;
    private String phone;
    private Gender gender;
    private String specialization;
    private String clinic;
    private String licenseNumber;
    private Long departmentId;
    private String departmentName;
    private boolean active;
}
