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
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.example.healthcare.dto.request.ChangePasswordRequest;
import org.example.healthcare.dto.request.LoginRequest;
import org.example.healthcare.dto.request.PatientSignUpRequest;
import org.example.healthcare.dto.request.ProfileUpdateRequest;
import org.example.healthcare.dto.response.AuthResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.example.healthcare.dto.request.LogoutRequest;
import org.example.healthcare.dto.request.PasswordResetConfirmRequest;
import org.example.healthcare.dto.request.PasswordResetRequest;
import org.example.healthcare.dto.request.RefreshTokenRequest;
import org.example.healthcare.dto.response.PasswordResetRequestResponse;
import org.example.healthcare.security.JwtAuthenticationFilter;
import org.example.healthcare.security.JwtService;
import org.example.healthcare.service.AuthService;
import org.example.healthcare.service.PasswordResetService;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "1. Authentication", description = "Sign up, log in (JWT + refresh token), Google login, log out, password reset")
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    @Operation(summary = "Sign up as a patient (public)",
            description = "Creates a PATIENT account and patient record (with a new patient number) and returns a token. "
                    + "Staff accounts are created by an admin. Google users can instead open /oauth2/authorization/google.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created - account and patient record saved, token in the body"),
            @ApiResponse(responseCode = "409", description = "Conflict - an account or patient record with this email already exists", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirements
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody PatientSignUpRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signUp(request));
    }

    @Operation(summary = "Log in with email and password (any role)",
            description = "Returns a JWT. In Swagger click Authorize and paste accessToken. "
                    + "Google login: open /oauth2/authorization/google in a browser tab.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - token in the body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - wrong email or password, or the account is deactivated or temporarily locked", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirements
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "Who am I?", description = "The account behind the token: role and doctor/patient/department id.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - the account behind the token")
    })
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/me")
    public AuthResponse me(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        return authService.me(user);
    }

    @Operation(summary = "Update my profile (any role)", description = "Name and phone; doctor/patient profiles follow.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - profile updated")
    })
    @PreAuthorize("isAuthenticated()")
    @PutMapping("/me")
    public AuthResponse updateMe(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
                                 @Valid @RequestBody ProfileUpdateRequest request) {
        return authService.updateProfile(user, request);
    }

    @Operation(summary = "Change (or set) my password",
            description = "Accounts created with Google have no password: they can set one without currentPassword. "
                    + "Every other session is ended; the answer holds new tokens for this device.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - password changed, new tokens in the body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - the current password is wrong, or the token is missing or invalid", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/change-password")
    public AuthResponse changePassword(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
                                       @Valid @RequestBody ChangePasswordRequest request) {
        return authService.changePassword(user, request);
    }

    @Operation(summary = "Get a new access token with a refresh token (public)",
            description = "Refresh tokens are ROTATED: the one you send stops working and a new one is returned. "
                    + "Sending an already-used refresh token ends every session of the account (theft protection).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK - new access and refresh token"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - the refresh token is invalid, expired, revoked, or was already used (then every session of the account is ended)", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirements
    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request.getRefreshToken());
    }

    @Operation(summary = "Log out of this device",
            description = "The access token used for this call is revoked at once; send the refresh token to end it too.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "No Content - logged out")
    })
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
                                       @RequestBody(required = false) LogoutRequest request,
                                       HttpServletRequest httpRequest) {
        JwtService.TokenClaims claims =
                (JwtService.TokenClaims) httpRequest.getAttribute(JwtAuthenticationFilter.TOKEN_CLAIMS_ATTRIBUTE);
        authService.logout(user, claims, request == null ? null : request.getRefreshToken());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Log out everywhere", description = "Ends every session of this account on every device.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "No Content - all sessions ended")
    })
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        authService.logoutEverywhere(user);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Forgot password: request a reset link (public)",
            description = "Always the same answer, whether the email exists or not. The link is valid 30 minutes. "
                    + "Without a mail server the token is written to the log (and returned when "
                    + "app.password-reset.expose-token=true, for development).")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Accepted")
    })
    @SecurityRequirements
    @PostMapping("/password-reset/request")
    public ResponseEntity<PasswordResetRequestResponse> requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(passwordResetService.request(request.getEmail()));
    }

    @Operation(summary = "Forgot password: set a new password with the token (public)",
            description = "The token works once. The account is unlocked and every existing session is ended.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "No Content - password changed, log in again"),
            @ApiResponse(responseCode = "400", description = "Bad Request - the token is invalid, already used or expired, or the new password is too weak", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @SecurityRequirements
    @PostMapping("/password-reset/confirm")
    public ResponseEntity<Void> confirmPasswordReset(@Valid @RequestBody PasswordResetConfirmRequest request) {
        passwordResetService.confirm(request.getToken(), request.getNewPassword());
        return ResponseEntity.noContent().build();
    }
}
