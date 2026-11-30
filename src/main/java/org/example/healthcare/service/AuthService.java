package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.ChangePasswordRequest;
import org.example.healthcare.dto.request.LoginRequest;
import org.example.healthcare.dto.request.PatientSignUpRequest;
import org.example.healthcare.dto.request.ProfileUpdateRequest;
import org.example.healthcare.dto.response.AuthResponse;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.entity.AppUser.AuthProvider;
import org.example.healthcare.entity.RevokedAccessToken;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.exception.GlobalExceptionHandler.DuplicateResourceException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.repository.RevokedAccessTokenRepository;
import org.example.healthcare.security.AppUserDetailsService;
import org.example.healthcare.security.AuthenticatedUser;
import org.example.healthcare.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final AppUserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final RevokedAccessTokenRepository revokedTokenRepository;
    private final PatientService patientService;
    private final AppUserDetailsService userDetailsService;
    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttemptService;
    private final RefreshTokenService refreshTokenService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    @Transactional(rollbackFor = Exception.class)
    public AuthResponse signUp(PatientSignUpRequest request) {
        String email = UserService.normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account with email " + email + " already exists");
        }
        AppUser account = new AppUser();
        account.setFullName(request.getFirstName().trim() + " " + request.getLastName().trim());
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        account.setPhone(request.getPhone());
        account.setRole(Role.PATIENT);
        account.setAuthProvider(AuthProvider.LOCAL);
        account.setEnabled(true);
        account.setLastLoginAt(LocalDateTime.now(clock));
        userRepository.save(account);

        patientService.createProfileForAccount(account, request.getGender(), request.getDateOfBirth(),
                request.getPhone(), false);
        return withTokens(userDetailsService.principalOf(account));
    }

    @Transactional(rollbackFor = Exception.class, noRollbackFor = AuthenticationException.class)
    public AuthResponse login(LoginRequest request) {
        String email = UserService.normalizeEmail(request.getEmail());
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, request.getPassword()));
        } catch (BadCredentialsException e) {
            loginAttemptService.loginFailed(email);
            throw e;
        }
        AuthenticatedUser user = (AuthenticatedUser) authentication.getPrincipal();
        loginAttemptService.loginSucceeded(findOrThrow(user.userId()));
        return withTokens(user);
    }

    @Transactional(rollbackFor = Exception.class, noRollbackFor = AuthenticationException.class)
    public AuthResponse refresh(String refreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(refreshToken);
        AuthenticatedUser user = userDetailsService.principalOf(rotation.user());
        return toResponse(user)
                .accessToken(jwtService.generateToken(user))
                .tokenType("Bearer")
                .expiresIn(jwtService.validitySeconds())
                .refreshToken(rotation.next().token())
                .refreshExpiresIn(rotation.next().expiresInSeconds())
                .build();
    }

    @Transactional(rollbackFor = Exception.class)
    public void logout(AuthenticatedUser user, JwtService.TokenClaims claims, String refreshToken) {
        if (claims != null && claims.jti() != null && !revokedTokenRepository.existsById(claims.jti())) {
            revokedTokenRepository.save(new RevokedAccessToken(claims.jti(), claims.expiresAt()));
        }
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenService.revoke(refreshToken, user.userId());
        }
        auditService.event(AuditAction.LOGOUT, user.userId(), user.email(), user.role(), "This device");
    }

    @Transactional(rollbackFor = Exception.class)
    public void logoutEverywhere(AuthenticatedUser user) {
        findOrThrow(user.userId()).invalidateAllTokens();
        refreshTokenService.revokeAll(user.userId());
        auditService.event(AuditAction.LOGOUT, user.userId(), user.email(), user.role(), "All devices");
    }

    public AuthResponse me(AuthenticatedUser user) {
        return toResponse(user).build();
    }

    @Transactional(rollbackFor = Exception.class)
    public AuthResponse updateProfile(AuthenticatedUser current, ProfileUpdateRequest request) {
        AppUser user = findOrThrow(current.userId());
        user.setFullName(request.getFullName().trim());
        user.setPhone(request.getPhone());
        if (current.doctorId() != null) {
            doctorRepository.findById(current.doctorId()).ifPresent(d -> {
                d.setFullName(user.getFullName());
                d.setPhone(user.getPhone());
            });
        }
        if (current.patientId() != null) {
            patientRepository.findById(current.patientId()).ifPresent(p -> {
                p.setPatientName(user.getFullName());
                p.setPhone(user.getPhone());
            });
        }
        return toResponse(userDetailsService.principalOf(user)).build();
    }

    @Transactional(rollbackFor = Exception.class)
    public AuthResponse changePassword(AuthenticatedUser current, ChangePasswordRequest request) {
        AppUser user = findOrThrow(current.userId());
        if (user.getPasswordHash() != null) {
            if (request.getCurrentPassword() == null
                    || !passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
                throw new BadCredentialsException("The current password is wrong");
            }
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.invalidateAllTokens();
        refreshTokenService.revokeAll(user.getUserId());
        return withTokens(userDetailsService.principalOf(user));
    }

    @Transactional(rollbackFor = Exception.class)
    public AuthResponse withTokens(AuthenticatedUser user) {
        RefreshTokenService.IssuedToken refresh = refreshTokenService.issue(user.userId());
        return toResponse(user)
                .accessToken(jwtService.generateToken(user))
                .tokenType("Bearer")
                .expiresIn(jwtService.validitySeconds())
                .refreshToken(refresh.token())
                .refreshExpiresIn(refresh.expiresInSeconds())
                .build();
    }

    private static AuthResponse.AuthResponseBuilder toResponse(AuthenticatedUser user) {
        return AuthResponse.builder()
                .userId(user.userId())
                .fullName(user.fullName())
                .email(user.email())
                .role(user.role())
                .doctorId(user.doctorId())
                .patientId(user.patientId())
                .departmentId(user.departmentId());
    }

    private AppUser findOrThrow(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }
}