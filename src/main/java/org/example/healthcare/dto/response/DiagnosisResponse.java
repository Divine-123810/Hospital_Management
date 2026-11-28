package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.Diagnosis.DiagnosisSeverity;
import org.example.healthcare.entity.Diagnosis.DiagnosisStatus;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DiagnosisResponse {

    private Long diagnosisId;
    private Long consultationId;
    private String code;
    private String description;
    private DiagnosisSeverity severity;
    private DiagnosisStatus status;
    private String notes;
    private LocalDateTime diagnosedAt;
    private LocalDateTime resolvedAt;
}
