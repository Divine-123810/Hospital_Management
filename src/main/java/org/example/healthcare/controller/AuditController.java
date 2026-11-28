package org.example.healthcare.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.response.AuditLogResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.service.AuditService;
import org.example.healthcare.service.PatientService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import org.example.healthcare.dto.response.ApiError;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "9. Audit trail", description = "Who read or changed which record, when, from where - including refused attempts")
public class AuditController {

    private final AuditService auditService;
    private final PatientService patientService;

    @Operation(summary = "Search the audit trail (ADMIN)",
            description = "Newest first. Filters combine. resourceType is the first part of the path, e.g. patients, "
                    + "appointments, consultations, users.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of audit entries, newest first")
    })
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/audit-logs")
    public PageResponse<AuditLogResponse> search(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long patientId,
            @Parameter(description = "VIEW, CREATE, UPDATE, DELETE, ACCESS_DENIED, LOGIN_SUCCESS, LOGIN_FAILURE, "
                    + "ACCOUNT_LOCKED, LOGOUT, TOKEN_REFRESH, PASSWORD_RESET, AUTOMATION")
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @Valid @ParameterObject PageParams paging) {
        return auditService.search(userId, patientId, action, resourceType, from, to, paging);
    }

    @Operation(summary = "Who accessed this patient's record (ADMIN, or the patient himself/herself)",
            description = "Every read and change of the patient's data, newest first.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - every read and change of this patient's data, newest first"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or @access.isPatient(#patientId)")
    @GetMapping("/patients/{patientId}/access-log")
    public PageResponse<AuditLogResponse> patientAccessLog(@PathVariable Long patientId,
                                                           @Valid @ParameterObject PageParams paging) {
        patientService.ensureExists(patientId);
        return auditService.search(null, patientId, null, null, null, null, paging);
    }
}
