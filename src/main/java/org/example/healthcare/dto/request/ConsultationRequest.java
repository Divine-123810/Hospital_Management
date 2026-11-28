package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.Valid;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "The doctor records a consultation for an APPROVED appointment, optionally with diagnoses and "
        + "prescriptions. Everything is saved in one transaction: all of it or nothing.")
public class ConsultationRequest {

    @Schema(example = "1")
    @NotNull(message = "Appointment id is required")
    @Positive(message = "Appointment id must be positive")
    private Long appointmentId;

    @Schema(example = "Headache and dizziness for 2 weeks")
    @NotBlank(message = "Chief complaint is required")
    @Size(max = 500, message = "Chief complaint must be at most 500 characters")
    private String chiefComplaint;

    @Schema(description = "Notes the patient can read", example = "BP 160/100. Lifestyle advice given.")
    @Size(max = 2000, message = "Clinical notes must be at most 2000 characters")
    private String clinicalNotes;

    @Schema(description = "Doctor-only notes, never shown to the patient or nurses")
    @Size(max = 2000, message = "Private notes must be at most 2000 characters")
    private String privateNotes;

    @Size(max = 20, message = "At most 20 diagnoses per consultation")
    private List<@NotNull @Valid DiagnosisRequest> diagnoses = new ArrayList<>();

    @Size(max = 20, message = "At most 20 prescriptions per consultation")
    private List<@NotNull @Valid PrescriptionRequest> prescriptions = new ArrayList<>();
}
