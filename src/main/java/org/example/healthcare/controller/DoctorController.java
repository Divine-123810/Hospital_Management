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
import org.example.healthcare.dto.request.AvailabilityRequest;
import org.example.healthcare.dto.request.DepartmentAssignmentRequest;
import org.example.healthcare.dto.request.DoctorRegistrationRequest;
import org.example.healthcare.dto.request.DoctorUpdateRequest;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.response.AppointmentResponse;
import org.example.healthcare.dto.response.AvailabilitySlotResponse;
import org.example.healthcare.dto.response.DoctorResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.service.AppointmentService;
import org.example.healthcare.service.DoctorService;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
@Tag(name = "4. Doctors", description = "Register doctors, departments, weekly availability and schedules")
public class DoctorController {

    private final DoctorService doctorService;
    private final AppointmentService appointmentService;

    @Operation(summary = "Register a doctor (ADMIN)",
            description = "Creates the doctor profile AND the doctor's login in one transaction. First and last name are "
                    + "joined into fullName.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created"),
            @ApiResponse(responseCode = "404", description = "Not Found - no department has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - the email or licence number is already used", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the department is inactive", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<DoctorResponse> register(@Valid @RequestBody DoctorRegistrationRequest request) {
        DoctorResponse created = doctorService.register(request);
        return ResponseEntity.created(URI.create("/api/doctors/" + created.getDoctorId())).body(created);
    }

    @Operation(summary = "List doctors (any logged-in user)",
            description = "Filter by department and/or specialization. sortBy: fullName (default), specialization, department, email.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of doctors")
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public PageResponse<DoctorResponse> list(
            @RequestParam(required = false) Long departmentId,
            @Parameter(description = "Part of the specialization, e.g. 'cardio'") @RequestParam(required = false) String specialization,
            @Parameter(description = "true = active only") @RequestParam(required = false) Boolean active,
            @Valid @ParameterObject PageParams paging) {
        return doctorService.list(departmentId, specialization, active, paging);
    }

    @Operation(summary = "My doctor profile (DOCTOR)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - my doctor profile"),
            @ApiResponse(responseCode = "404", description = "Not Found - this account has no doctor profile", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('DOCTOR')")
    @GetMapping("/me")
    public DoctorResponse me(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        if (user.doctorId() == null) {
            throw new ResourceNotFoundException("This account has no doctor profile");
        }
        return doctorService.get(user.doctorId());
    }

    @Operation(summary = "Get one doctor (any logged-in user)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the doctor"),
            @ApiResponse(responseCode = "404", description = "Not Found - no doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public DoctorResponse get(@PathVariable Long id) {
        return doctorService.get(id);
    }

    @Operation(summary = "Update a doctor profile (ADMIN, or the doctor himself/herself)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - profile updated"),
            @ApiResponse(responseCode = "404", description = "Not Found - no doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or @access.isDoctor(#id)")
    @PutMapping("/{id}")
    public DoctorResponse update(@PathVariable Long id, @Valid @RequestBody DoctorUpdateRequest request) {
        return doctorService.update(id, request);
    }

    @Operation(summary = "Assign a doctor to a department (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the doctor now belongs to the department"),
            @ApiResponse(responseCode = "404", description = "Not Found - no doctor or department has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the department is inactive", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/department")
    public DoctorResponse assignDepartment(@PathVariable Long id, @Valid @RequestBody DepartmentAssignmentRequest request) {
        return doctorService.assignDepartment(id, request.getDepartmentId());
    }

    @Operation(summary = "Weekly availability of a doctor (any logged-in user)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the weekly working hours"),
            @ApiResponse(responseCode = "404", description = "Not Found - no doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}/availability")
    public List<AvailabilitySlotResponse> availability(@PathVariable Long id) {
        return doctorService.getAvailability(id);
    }

    @Operation(summary = "Replace the weekly availability (ADMIN, or the doctor himself/herself)",
            description = "Appointments can only be booked inside these windows. Times on the hour or half-hour, "
                    + "no overlapping windows on the same day.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the new weekly working hours"),
            @ApiResponse(responseCode = "404", description = "Not Found - no doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - a window is not on the hour or half-hour, or two windows overlap on the same day", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or @access.isDoctor(#id)")
    @PutMapping("/{id}/availability")
    public List<AvailabilitySlotResponse> replaceAvailability(@PathVariable Long id,
                                                              @Valid @RequestBody AvailabilityRequest request) {
        return doctorService.replaceAvailability(id, request);
    }

    @Operation(summary = "A doctor's appointment schedule (ADMIN, RECEPTIONIST, or the doctor)",
            description = "All statuses, from 'from' (default: now). sortBy: startTime (default), status, patient.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of the doctor's appointments"),
            @ApiResponse(responseCode = "404", description = "Not Found - no doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isDoctor(#id)")
    @GetMapping("/{id}/appointments")
    public PageResponse<AppointmentResponse> schedule(
            @PathVariable Long id,
            @Parameter(example = "2026-12-01T00:00:00") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @Parameter(example = "2026-12-31T23:59:59") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @Valid @ParameterObject PageParams paging) {
        return appointmentService.doctorSchedule(id, from, to, paging);
    }
}
