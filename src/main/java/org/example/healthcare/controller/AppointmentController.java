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
import org.example.healthcare.dto.request.AppointmentRequest;
import org.example.healthcare.dto.request.AppointmentSelfRequest;
import org.example.healthcare.dto.request.BatchBookingRequest;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.request.ReasonRequest;
import org.example.healthcare.dto.request.RescheduleRequest;
import org.example.healthcare.dto.response.AppointmentResponse;
import org.example.healthcare.dto.response.BatchBookingResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.service.AppointmentBatchService;
import org.example.healthcare.service.AppointmentService;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
@Tag(name = "6. Appointments", description = "Request, schedule, approve, reject, reschedule, cancel. "
        + "REQUESTED -> APPROVED -> COMPLETED (by consultation) | NO_SHOW; REJECTED; CANCELLED.")
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final AppointmentBatchService batchService;

    @Operation(summary = "Request an appointment (PATIENT, for himself/herself)",
            description = "Status REQUESTED until a receptionist, admin or the doctor approves it. Must be a 30-minute "
                    + "slot inside the doctor's availability, with no overlap for the doctor or the patient.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created - REQUESTED"),
            @ApiResponse(responseCode = "404", description = "Not Found - no doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - the doctor or you already have an appointment at that time", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - not a 30-minute slot on the hour or half-hour, in the past, outside the doctor's working hours, or the doctor is inactive", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('PATIENT')")
    @PostMapping("/request")
    public ResponseEntity<AppointmentResponse> request(@Valid @RequestBody AppointmentSelfRequest request,
                                                       @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser patient) {
        AppointmentResponse created = appointmentService.request(request, patient);
        return ResponseEntity.created(URI.create("/api/appointments/" + created.getAppointmentId())).body(created);
    }

    @Operation(summary = "Schedule an appointment (ADMIN, RECEPTIONIST, or the DOCTOR for himself/herself)",
            description = "APPROVED at once. Same slot rules as a request.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created - APPROVED"),
            @ApiResponse(responseCode = "404", description = "Not Found - no patient or doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - the doctor or the patient already has an appointment at that time", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - not a 30-minute slot on the hour or half-hour, in the past, outside the doctor's working hours, or the doctor is inactive", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isDoctor(#request.doctorId)")
    @PostMapping
    public ResponseEntity<AppointmentResponse> schedule(@Valid @RequestBody AppointmentRequest request,
                                                        @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser actor) {
        AppointmentResponse created = appointmentService.schedule(request, actor);
        return ResponseEntity.created(URI.create("/api/appointments/" + created.getAppointmentId())).body(created);
    }

    @Operation(summary = "Schedule several appointments at once (ADMIN, RECEPTIONIST)",
            description = "ONE transaction with a SAVEPOINT per entry: a refused entry is rolled back alone and reported "
                    + "in results; the others are committed together. An unexpected error rolls back the whole batch.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - check booked, failed and each result")
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @PostMapping("/batch")
    public BatchBookingResponse batch(@Valid @RequestBody BatchBookingRequest request,
                                      @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser actor) {
        return batchService.bookAll(request, actor);
    }

    @Operation(summary = "List appointments (any logged-in user, scoped)",
            description = "PATIENT: own only. DOCTOR: own only. NURSE: own department. ADMIN/RECEPTIONIST: all. "
                    + "sortBy: startTime (default), status, doctor, patient, createdAt.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of appointments, limited to the ones you may see")
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public PageResponse<AppointmentResponse> list(
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) AppointmentStatus status,
            @Parameter(example = "2026-12-01T00:00:00") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @Parameter(example = "2026-12-31T23:59:59") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @Valid @ParameterObject PageParams paging,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser viewer) {
        return appointmentService.list(doctorId, patientId, status, from, to, paging, viewer);
    }

    @Operation(summary = "Reminder list (ADMIN, RECEPTIONIST)",
            description = "APPROVED appointments starting within the next hours, with the patient's phone and email, "
                    + "for reminder calls or SMS.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - upcoming APPROVED appointments with the patient's phone and email")
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @GetMapping("/reminders")
    public java.util.List<org.example.healthcare.dto.response.AppointmentReminderResponse> reminders(
            @Parameter(description = "1 to 168 hours", example = "24")
            @RequestParam(defaultValue = "24") @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(168) int withinHours) {
        return appointmentService.upcomingReminders(withinHours);
    }

    @Operation(summary = "Get one appointment (ADMIN, RECEPTIONIST, its doctor or its patient)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the appointment"),
            @ApiResponse(responseCode = "404", description = "Not Found - no appointment has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isPartyToAppointment(#id)")
    @GetMapping("/{id}")
    public AppointmentResponse get(@PathVariable Long id) {
        return appointmentService.get(id);
    }

    @Operation(summary = "Approve a REQUESTED appointment (ADMIN, RECEPTIONIST, its doctor)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the appointment is now APPROVED"),
            @ApiResponse(responseCode = "404", description = "Not Found - no appointment has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - only a future REQUESTED appointment can be approved", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isDoctorOfAppointment(#id)")
    @PatchMapping("/{id}/approve")
    public AppointmentResponse approve(@PathVariable Long id) {
        return appointmentService.approve(id);
    }

    @Operation(summary = "Reject a REQUESTED appointment (ADMIN, RECEPTIONIST, its doctor)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the appointment is now REJECTED"),
            @ApiResponse(responseCode = "404", description = "Not Found - no appointment has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - only a REQUESTED appointment can be rejected", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isDoctorOfAppointment(#id)")
    @PatchMapping("/{id}/reject")
    public AppointmentResponse reject(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        return appointmentService.reject(id, request.getReason());
    }

    @Operation(summary = "Reschedule (ADMIN, RECEPTIONIST, its doctor or its patient)",
            description = "When the PATIENT reschedules, the appointment goes back to REQUESTED and needs approval again.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - moved; it is REQUESTED again when the patient moved it"),
            @ApiResponse(responseCode = "404", description = "Not Found - no appointment has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - the doctor or the patient already has an appointment at the new time", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the appointment is not REQUESTED/APPROVED, or the new time is not a valid slot", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isPartyToAppointment(#id)")
    @PatchMapping("/{id}/reschedule")
    public AppointmentResponse reschedule(@PathVariable Long id, @Valid @RequestBody RescheduleRequest request,
                                          @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser actor) {
        return appointmentService.reschedule(id, request, actor);
    }

    @Operation(summary = "Cancel (ADMIN, RECEPTIONIST, its doctor or its patient)",
            description = "Only before the appointment time; afterwards mark it NO_SHOW.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the appointment is now CANCELLED"),
            @ApiResponse(responseCode = "404", description = "Not Found - no appointment has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the appointment is already final or its time has passed", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isPartyToAppointment(#id)")
    @PatchMapping("/{id}/cancel")
    public AppointmentResponse cancel(@PathVariable Long id, @Valid @RequestBody ReasonRequest request) {
        return appointmentService.cancel(id, request.getReason());
    }

    @Operation(summary = "Mark NO_SHOW (ADMIN, RECEPTIONIST, its doctor)", description = "Only after the start time.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the appointment is now NO_SHOW"),
            @ApiResponse(responseCode = "404", description = "Not Found - no appointment has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - only an APPROVED appointment whose time has passed can be NO_SHOW", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST') or @access.isDoctorOfAppointment(#id)")
    @PatchMapping("/{id}/no-show")
    public AppointmentResponse noShow(@PathVariable Long id) {
        return appointmentService.markNoShow(id);
    }
}
