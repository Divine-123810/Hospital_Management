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
import org.example.healthcare.dto.request.RoleAssignmentRequest;
import org.example.healthcare.dto.request.StaffCreateRequest;
import org.example.healthcare.dto.request.UserStatusRequest;
import org.example.healthcare.dto.request.UserUpdateRequest;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.dto.response.RoleResponse;
import org.example.healthcare.dto.response.UserResponse;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.service.UserService;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "2. Users & roles (ADMIN)", description = "Staff accounts, activation, role assignment, users by role")
public class UserController {

    private final UserService userService;

    @Operation(summary = "Create a staff account (ADMIN, NURSE or RECEPTIONIST)",
            description = "Doctors: POST /api/doctors. Patients: POST /api/patients. A NURSE needs a departmentId.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created"),
            @ApiResponse(responseCode = "404", description = "Not Found - no department has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Conflict - an account with this email already exists", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the department is inactive", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping("/staff")
    public ResponseEntity<UserResponse> createStaff(@Valid @RequestBody StaffCreateRequest request) {
        UserResponse created = userService.createStaff(request);
        return ResponseEntity.created(URI.create("/api/users/" + created.getUserId())).body(created);
    }

    @Operation(summary = "List users, filtered by role",
            description = "sortBy: fullName (default), email, role, createdAt, lastLoginAt. search matches name or email.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - one page of users")
    })
    @GetMapping
    public PageResponse<UserResponse> list(
            @Parameter(description = "ADMIN, DOCTOR, NURSE, RECEPTIONIST or PATIENT") @RequestParam(required = false) Role role,
            @Parameter(description = "true = active only, false = deactivated only") @RequestParam(required = false) Boolean enabled,
            @Parameter(description = "Part of the name or email") @RequestParam(required = false) String search,
            @Valid @ParameterObject PageParams paging) {
        return userService.list(role, enabled, search, paging);
    }

    @Operation(summary = "All roles and what they may do")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - every role and what it may do")
    })
    @GetMapping("/roles")
    public List<RoleResponse> roles() {
        return userService.roles();
    }

    @Operation(summary = "Get one user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the user"),
            @ApiResponse(responseCode = "404", description = "Not Found - no user has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return userService.get(id);
    }

    @Operation(summary = "Update a user's information", description = "Name, phone and (nurse/receptionist) department.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - user updated"),
            @ApiResponse(responseCode = "404", description = "Not Found - no user or department has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - the department is inactive", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        return userService.update(id, request);
    }

    @Operation(summary = "Activate or deactivate an account",
            description = "A deactivated user cannot log in and his/her tokens stop working immediately. "
                    + "You cannot deactivate yourself or the last active admin.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the account is activated or deactivated"),
            @ApiResponse(responseCode = "404", description = "Not Found - no user has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - you cannot deactivate yourself or the last active admin", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping("/{id}/status")
    public UserResponse setStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest request,
                                  @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser admin) {
        return userService.setEnabled(id, request.getEnabled(), admin);
    }

    @Operation(summary = "Unlock an account locked after too many failed logins")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the account is unlocked"),
            @ApiResponse(responseCode = "404", description = "Not Found - no user has this id", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping("/{id}/unlock")
    public UserResponse unlock(@PathVariable Long id) {
        return userService.unlock(id);
    }

    @Operation(summary = "Assign a role",
            description = "Between staff roles only (ADMIN, NURSE, RECEPTIONIST). Not your own role, not the last admin.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the role is changed"),
            @ApiResponse(responseCode = "404", description = "Not Found - no user or department has this id", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Unprocessable Entity - not a staff role, your own role, or the last active admin", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PatchMapping("/{id}/role")
    public UserResponse assignRole(@PathVariable Long id, @Valid @RequestBody RoleAssignmentRequest request,
                                   @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser admin) {
        return userService.changeRole(id, request, admin);
    }
}
