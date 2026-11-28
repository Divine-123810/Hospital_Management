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
import org.example.healthcare.dto.request.DepartmentRequest;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.response.DepartmentResponse;
import org.example.healthcare.dto.response.DoctorResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.service.DepartmentService;
import org.example.healthcare.service.DoctorService;

@RestController
@RequestMapping("/api/departments")
@RequiredArgsConstructor
@Tag(name = "3. Departments", description = "Hospital departments (ADMIN manages them, everyone can read them)")
public class DepartmentController {

    private final DepartmentService departmentService;
    private final DoctorService doctorService;

    @Operation(summary = "Create a department (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created"),
            @ApiResponse(responseCode = "409", description = "Conflict - a department with this name already exists", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<DepartmentResponse> create(@Valid @RequestBody DepartmentRequest request) {
        DepartmentResponse created = departmentService.create(request);
        return ResponseEntity.created(URI.create("/api/departments/" + created.getDepartmentId())).body(created);
    }

    @Operation(summary = "List departments", description = "sortBy: name (default), createdAt.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of departments")
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public PageResponse<DepartmentResponse> list(
            @Parameter(description = "true = active only") @RequestParam(required = false) Boolean active,
            @Valid @ParameterObject PageParams paging) {
        return departmentService.list(active, paging);
    }

    @Operation(summary = "Get one department")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the department"),
            @ApiResponse(responseCode = "404", description = "Not Found - no department has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public DepartmentResponse get(@PathVariable Long id) {
        return departmentService.get(id);
    }

    @Operation(summary = "Doctors of a department")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of the department's doctors"),
            @ApiResponse(responseCode = "404", description = "Not Found - no department has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}/doctors")
    public PageResponse<DoctorResponse> doctors(@PathVariable Long id, @Valid @ParameterObject PageParams paging) {
        departmentService.get(id);
        return doctorService.list(id, null, null, paging);
    }

    @Operation(summary = "Update a department (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - department updated"),
            @ApiResponse(responseCode = "404", description = "Not Found - no department has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - another department already has this name", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public DepartmentResponse update(@PathVariable Long id, @Valid @RequestBody DepartmentRequest request) {
        return departmentService.update(id, request);
    }

    @Operation(summary = "Activate a department (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the department is active"),
            @ApiResponse(responseCode = "404", description = "Not Found - no department has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/activate")
    public DepartmentResponse activate(@PathVariable Long id) {
        return departmentService.setActive(id, true);
    }

    @Operation(summary = "Deactivate a department (ADMIN)",
            description = "Departments are never deleted, because doctors and history refer to them.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the department is inactive"),
            @ApiResponse(responseCode = "404", description = "Not Found - no department has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/deactivate")
    public DepartmentResponse deactivate(@PathVariable Long id) {
        return departmentService.setActive(id, false);
    }
}
