package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "A consultation with its diagnoses and prescriptions. privateNotes is only shown to doctors and admins.")
public class ConsultationResponse {

    private Long consultationId;
    private Long appointmentId;
    private Long patientId;
    private String patientName;
    private Long doctorId;
    private String doctorName;
    private LocalDateTime consultationDate;
    private String chiefComplaint;
    private String clinicalNotes;
    private String privateNotes;
    private List<DiagnosisResponse> diagnoses = new ArrayList<>();
    private List<PrescriptionResponse> prescriptions = new ArrayList<>();
}
