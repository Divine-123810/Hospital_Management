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
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.request.PatientRegistrationRequest;
import org.example.healthcare.dto.request.PatientSelfUpdateRequest;
import org.example.healthcare.dto.request.PatientUpdateRequest;
import org.example.healthcare.dto.request.PrimaryDoctorRequest;
import org.example.healthcare.dto.response.AppointmentResponse;
import org.example.healthcare.dto.response.ConsultationResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.dto.response.PatientResponse;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.service.AppointmentService;
import org.example.healthcare.service.MedicalRecordService;
import org.example.healthcare.service.PatientService;

@RestController
@RequestMapping("/api/patients")
@RequiredArgsConstructor
@Tag(name = "5. Patients", description = "Registration, patient numbers, search, records and medical history")
public class PatientController {

    private final PatientService patientService;
    private final MedicalRecordService medicalRecordService;
    private final AppointmentService appointmentService;

    @Operation(summary = "Register a patient (ADMIN, RECEPTIONIST)",
            description = "Generates a unique patient number (PAT-<year>-<000001>). Send a password to also create the "
                    + "patient's login.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created"),
            @ApiResponse(responseCode = "404", description = "Not Found - no doctor has the given primaryDoctorId", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - a patient or account with this email or national ID already exists", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the chosen primary doctor is inactive", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @PostMapping
    public ResponseEntity<PatientResponse> register(@Valid @RequestBody PatientRegistrationRequest request) {
        PatientResponse created = patientService.register(request);
        return ResponseEntity.created(URI.create("/api/patients/" + created.getPatientId())).body(created);
    }

    @Operation(summary = "List / search patients (ADMIN, RECEPTIONIST, DOCTOR, NURSE)",
            description = "A DOCTOR only gets his/her assigned patients and a NURSE the patients of his/her department, "
                    + "whatever filters are sent. sortBy: name (default), patientNumber, dateOfBirth, createdAt, email.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of patients, limited to the ones you may see")
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','DOCTOR','NURSE')")
    @GetMapping
    public PageResponse<PatientResponse> list(
            @Parameter(description = "Part of the patient's name") @RequestParam(required = false) String name,
            @Parameter(description = "Only patients of this primary doctor (admin/receptionist)") @RequestParam(required = false) Long doctorId,
            @Valid @ParameterObject PageParams paging,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser viewer) {
        return patientService.list(name, doctorId, paging, viewer);
    }

    @Operation(summary = "Search by patient number",
            description = "Same visibility as GET /api/patients/{id}: a patient number from someone you may not see gives 403.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the patient"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient has this number", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/number/{patientNumber}")
    public PatientResponse byNumber(@Parameter(example = "PAT-2026-000001") @PathVariable String patientNumber) {
        return patientService.getByPatientNumber(patientNumber);
    }

    @Operation(summary = "My patient record (PATIENT)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - my patient record"),
            @ApiResponse(responseCode = "404", description = "Not Found - this account has no patient record", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('PATIENT')")
    @GetMapping("/me")
    public PatientResponse me(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        return patientService.getOwn(user);
    }

    @Operation(summary = "Update my patient record (PATIENT)",
            description = "Contact details always; gender and date of birth only while empty (after Google sign-up).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - record updated"),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - gender or date of birth is already recorded; the front desk corrects it", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('PATIENT')")
    @PutMapping("/me")
    public PatientResponse updateMe(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
                                    @Valid @RequestBody PatientSelfUpdateRequest request) {
        return patientService.updateOwn(user, request);
    }

    @Operation(summary = "Get one patient",
            description = "ADMIN and RECEPTIONIST (demographics only), the assigned DOCTOR, a NURSE of the patient's "
                    + "department, or the patient himself/herself. Changing the id in the URL gives 403.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the patient"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.canViewPatient(#id)")
    @GetMapping("/{id}")
    public PatientResponse get(@PathVariable Long id) {
        return patientService.get(id);
    }

    @Operation(summary = "Update a patient record (ADMIN, RECEPTIONIST)",
            description = "Patient number and email cannot change. Concurrent edits: the second save gets 409.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - record updated"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - another patient has this national ID, or someone saved this record at the same time", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @PutMapping("/{id}")
    public PatientResponse update(@PathVariable Long id, @Valid @RequestBody PatientUpdateRequest request) {
        return patientService.update(id, request);
    }

    @Operation(summary = "Assign (or remove) the primary doctor (ADMIN, RECEPTIONIST)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - primary doctor changed"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient or doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the doctor is inactive", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @PatchMapping("/{id}/primary-doctor")
    public PatientResponse assignPrimaryDoctor(@PathVariable Long id, @Valid @RequestBody PrimaryDoctorRequest request) {
        return patientService.assignPrimaryDoctor(id, request.getDoctorId());
    }

    @Operation(summary = "Medical history: consultations with diagnoses and prescriptions",
            description = "ADMIN, the assigned DOCTOR, a NURSE of the department, or the patient. Never RECEPTIONIST. "
                    + "Newest first by default. Doctor-only private notes are hidden from patients and nurses.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of consultations, newest first"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.canViewMedicalRecords(#id)")
    @GetMapping("/{id}/medical-history")
    public PageResponse<ConsultationResponse> medicalHistory(
            @PathVariable Long id, @Valid @ParameterObject PageParams paging,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser viewer) {
        return medicalRecordService.history(id, paging, viewer);
    }

    @Operation(summary = "A patient's appointments",
            description = "Whoever may see the patient. A doctor sees only his/her own appointments with this patient.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of the patient's appointments")
    })
    @PreAuthorize("@access.canViewPatient(#id)")
    @GetMapping("/{id}/appointments")
    public PageResponse<AppointmentResponse> appointments(
            @PathVariable Long id,
            @RequestParam(required = false) AppointmentStatus status,
            @Valid @ParameterObject PageParams paging,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser viewer) {
        return appointmentService.list(null, id, status, null, null, paging, viewer);
    }
}
