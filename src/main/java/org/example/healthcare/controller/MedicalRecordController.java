package org.example.healthcare.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.response.ApiError;
import org.example.healthcare.security.AuthenticatedUser;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import org.example.healthcare.dto.request.ConsultationRequest;
import org.example.healthcare.dto.request.DiagnosisRequest;
import org.example.healthcare.dto.request.PrescriptionRequest;
import org.example.healthcare.dto.request.ReasonRequest;
import org.example.healthcare.dto.response.ConsultationResponse;
import org.example.healthcare.dto.response.DiagnosisResponse;
import org.example.healthcare.dto.response.PrescriptionResponse;
import org.example.healthcare.service.MedicalRecordService;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "7. Medical records", description = "Consultations, diagnoses and prescriptions (written by DOCTORs only)")
public class MedicalRecordController {

    private final MedicalRecordService medicalRecordService;

    @Operation(summary = "Record a consultation (DOCTOR, for his/her own APPROVED appointment)",
            description = "Optionally with diagnoses and prescriptions. ONE transaction: everything is saved and the "
                    + "appointment becomes COMPLETED, or nothing is saved.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created"),
            @ApiResponse(responseCode = "404", description = "Not Found - no appointment has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - this appointment already has a consultation", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the appointment is not APPROVED, or its day has not come yet", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('DOCTOR')")
    @PostMapping("/consultations")
    public ResponseEntity<ConsultationResponse> create(@Valid @RequestBody ConsultationRequest request,
                                                       @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser doctor) {
        ConsultationResponse created = medicalRecordService.createConsultation(request, doctor);
        return ResponseEntity.created(URI.create("/api/consultations/" + created.getConsultationId())).body(created);
    }

    @Operation(summary = "Get one consultation",
            description = "ADMIN, the assigned DOCTOR, a NURSE of the department, or the patient (private notes hidden).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the consultation with its diagnoses and prescriptions"),
            @ApiResponse(responseCode = "404", description = "Not Found - no consultation has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.canViewConsultation(#id)")
    @GetMapping("/consultations/{id}")
    public ConsultationResponse get(@PathVariable Long id,
                                    @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser viewer) {
        return medicalRecordService.getConsultation(id, viewer);
    }

    @Operation(summary = "Add a diagnosis to a consultation (the consultation's DOCTOR)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created"),
            @ApiResponse(responseCode = "404", description = "Not Found - no consultation has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.isConsultationDoctor(#id)")
    @PostMapping("/consultations/{id}/diagnoses")
    public ResponseEntity<DiagnosisResponse> addDiagnosis(@PathVariable Long id, @Valid @RequestBody DiagnosisRequest request) {
        DiagnosisResponse created = medicalRecordService.addDiagnosis(id, request);
        return ResponseEntity.created(URI.create("/api/consultations/" + id)).body(created);
    }

    @Operation(summary = "Prescribe medication (the consultation's DOCTOR)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created"),
            @ApiResponse(responseCode = "404", description = "Not Found - no consultation has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.isConsultationDoctor(#id)")
    @PostMapping("/consultations/{id}/prescriptions")
    public ResponseEntity<PrescriptionResponse> addPrescription(@PathVariable Long id,
                                                                @Valid @RequestBody PrescriptionRequest request) {
        PrescriptionResponse created = medicalRecordService.addPrescription(id, request);
        return ResponseEntity.created(URI.create("/api/consultations/" + id)).body(created);
    }

    @Operation(summary = "Mark a diagnosis RESOLVED (the diagnosing DOCTOR)", description = "Kept in the history.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the diagnosis is RESOLVED"),
            @ApiResponse(responseCode = "404", description = "Not Found - no diagnosis has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the diagnosis is already resolved", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.isDiagnosisDoctor(#id)")
    @PatchMapping("/diagnoses/{id}/resolve")
    public DiagnosisResponse resolve(@PathVariable Long id) {
        return medicalRecordService.resolveDiagnosis(id);
    }

    @Operation(summary = "Discontinue a prescription (the prescribing DOCTOR)", description = "Kept in the history.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the prescription is DISCONTINUED"),
            @ApiResponse(responseCode = "404", description = "Not Found - no prescription has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the prescription is already discontinued", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.isPrescriptionDoctor(#id)")
    @PatchMapping("/prescriptions/{id}/discontinue")
    public PrescriptionResponse discontinue(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        return medicalRecordService.discontinuePrescription(id, request.getReason());
    }
}
