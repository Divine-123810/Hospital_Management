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
import org.example.healthcare.dto.request.ObservationRequest;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.response.ObservationResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.entity.Observation.ObservationType;
import org.example.healthcare.service.ObservationService;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "8. Observations", description = "Vital signs and nursing notes. Corrections keep the full history.")
public class ObservationController {

    private final ObservationService observationService;

    @Operation(summary = "Record an observation (NURSE of the patient's department, or the assigned DOCTOR)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.canRecordObservation(#patientId)")
    @PostMapping("/patients/{patientId}/observations")
    public ResponseEntity<ObservationResponse> record(@PathVariable Long patientId,
                                                      @Valid @RequestBody ObservationRequest request,
                                                      @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        ObservationResponse created = observationService.record(patientId, request, user);
        return ResponseEntity.created(URI.create("/api/patients/" + patientId + "/observations")).body(created);
    }

    @Operation(summary = "A patient's observations",
            description = "ADMIN, assigned DOCTOR, NURSE of the department, or the patient. Newest first. "
                    + "includeSuperseded=true also lists values that were later corrected.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of observations, newest first"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.canViewMedicalRecords(#patientId)")
    @GetMapping("/patients/{patientId}/observations")
    public PageResponse<ObservationResponse> list(
            @PathVariable Long patientId,
            @RequestParam(required = false) ObservationType type,
            @RequestParam(defaultValue = "false") boolean includeSuperseded,
            @Valid @ParameterObject PageParams paging) {
        return observationService.list(patientId, type, includeSuperseded, paging);
    }

    @Operation(summary = "Correct (update) an observation (NURSE of the department, or the assigned DOCTOR)",
            description = "Saves the corrected value as a new observation that supersedes this one. The old value stays "
                    + "in the history, flagged superseded.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the new, current observation"),
            @ApiResponse(responseCode = "404", description = "Not Found - no observation has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - this value was already corrected, or the type differs from the original", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("@access.canCorrectObservation(#id)")
    @PutMapping("/observations/{id}")
    public ObservationResponse correct(@PathVariable Long id, @Valid @RequestBody ObservationRequest request,
                                       @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        return observationService.correct(id, request, user);
    }
}
