package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.Prescription.PrescriptionStatus;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PrescriptionResponse {

    private Long prescriptionId;
    private Long consultationId;
    private String medicationName;
    private String dosage;
    private String frequency;
    private String route;
    private Integer durationDays;
    private String instructions;
    private PrescriptionStatus status;
    private LocalDateTime prescribedAt;
    private LocalDateTime discontinuedAt;
    private String discontinuedReason;
}
