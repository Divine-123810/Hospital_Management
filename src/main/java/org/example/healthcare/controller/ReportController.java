package org.example.healthcare.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.response.ReportResponses.*;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.security.AuthenticatedUser;
import org.example.healthcare.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import org.example.healthcare.dto.response.ApiError;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@Tag(name = "10. Reports & dashboards", description = "Statistics for a period (default: last 30 days, at most 366 days)")
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "Hospital dashboard (ADMIN)",
            description = "Patients, doctors, appointments by status, no-show and cancellation rates, consultations.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the dashboard"),
            @ApiResponse(responseCode = "400", description = "Bad Request - 'from' is after 'to', or the period is longer than 366 days", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/summary")
    public DashboardSummary summary(
            @Parameter(example = "2026-11-01") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(example = "2026-11-30") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.summary(from, to);
    }

    @Operation(summary = "Appointments per day (ADMIN, RECEPTIONIST)", description = "One row per day, empty days included.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one row per day"),
            @ApiResponse(responseCode = "400", description = "Bad Request - 'from' is after 'to', or the period is longer than 366 days", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    @GetMapping("/appointments-per-day")
    public List<DailyAppointments> perDay(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.appointmentsPerDay(from, to);
    }

    @Operation(summary = "Busiest departments (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - departments, busiest first"),
            @ApiResponse(responseCode = "400", description = "Bad Request - 'from' is after 'to', or the period is longer than 366 days", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/departments")
    public List<DepartmentReport> departments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.departments(from, to);
    }

    @Operation(summary = "My doctor dashboard (DOCTOR)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - my statistics"),
            @ApiResponse(responseCode = "400", description = "Bad Request - 'from' is after 'to', or the period is longer than 366 days", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Not Found - this account has no doctor profile", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('DOCTOR')")
    @GetMapping("/doctors/me")
    public DoctorReport myReport(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (user.doctorId() == null) {
            throw new ResourceNotFoundException("This account has no doctor profile");
        }
        return reportService.doctor(user.doctorId(), from, to);
    }

    @Operation(summary = "A doctor's statistics (ADMIN, or the doctor)",
            description = "Appointments by status, no-show rate, distinct patients, consultations, top 5 diagnoses.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the doctor's statistics"),
            @ApiResponse(responseCode = "400", description = "Bad Request - 'from' is after 'to', or the period is longer than 366 days", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Not Found - no doctor has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or @access.isDoctor(#id)")
    @GetMapping("/doctors/{id}")
    public DoctorReport doctor(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.doctor(id, from, to);
    }
}
