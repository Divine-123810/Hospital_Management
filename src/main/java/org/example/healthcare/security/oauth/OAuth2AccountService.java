package org.example.healthcare.security.oauth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.AuthProvider;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.exception.GlobalExceptionHandler.DuplicateResourceException;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.security.AppUserDetailsService;
import org.example.healthcare.security.AuthenticatedUser;
import org.example.healthcare.service.PatientService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class OAuth2AccountService {

    private final AppUserRepository userRepository;
    private final PatientService patientService;
    private final AppUserDetailsService userDetailsService;
    private final Clock clock;

    @Transactional(rollbackFor = Exception.class)
    public AuthenticatedUser loginWithGoogle(GoogleUserInfo google) {
        if (google.subject() == null || google.subject().isBlank()) {
            throw error("invalid_user_info", "Google did not return an account id");
        }
        if (google.email() == null || !google.emailVerified()) {
            throw error("email_not_verified", "Your Google email address is not verified, so it cannot be used to log in");
        }
        String email = google.email().trim().toLowerCase();

        AppUser user = userRepository.findByProviderId(google.subject())
                .orElseGet(() -> linkOrRegister(google, email));

        if (!user.isEnabled()) {
            throw error("account_disabled", "This account is deactivated. Please contact the hospital.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (user.isLockedAt(now)) {
            throw error("account_locked", "This account is temporarily locked after too many failed logins");
        }
        user.setLastLoginAt(now);
        user.setFailedLoginAttempts(0);
        return userDetailsService.principalOf(user);
    }

    private AppUser linkOrRegister(GoogleUserInfo google, String email) {
        Optional<AppUser> existing = userRepository.findByEmail(email);
        if (existing.isPresent()) {
            AppUser user = existing.get();
            if (user.getProviderId() != null && !user.getProviderId().equals(google.subject())) {
                throw error("account_already_linked",
                        "This email is already linked to a different Google account");
            }
            if (!user.isEnabled()) {
                throw error("account_disabled", "This account is deactivated. Please contact the hospital.");
            }

            user.setProviderId(google.subject());
            log.info("Linked account {} ({}) to its Google identity", user.getUserId(), user.getRole());
            return user;
        }
        return register(google, email);
    }

    private AppUser register(GoogleUserInfo google, String email) {
        AppUser user = new AppUser();
        user.setFullName(google.displayName(email));
        user.setEmail(email);
        user.setPasswordHash(null);
        user.setRole(Role.PATIENT);
        user.setAuthProvider(AuthProvider.GOOGLE);
        user.setProviderId(google.subject());
        user.setEnabled(true);
        AppUser saved = userRepository.save(user);
        try {
            patientService.createProfileForAccount(saved, null, null, null, true);
        } catch (DuplicateResourceException e) {
            throw error("patient_record_conflict", e.getMessage());
        }
        log.info("Registered new PATIENT account {} through Google login", saved.getUserId());
        return saved;
    }

    private static OAuth2AuthenticationException error(String code, String message) {
        return new OAuth2AuthenticationException(new OAuth2Error(code, message, null), message);
    }

    public record GoogleUserInfo(String subject, String email, boolean emailVerified, String name) {

        public static GoogleUserInfo from(Map<String, Object> attributes) {
            Object verified = attributes.get("email_verified");
            boolean emailVerified = verified instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(verified));
            return new GoogleUserInfo(
                    asString(attributes.get("sub")),
                    asString(attributes.get("email")),
                    emailVerified,
                    asString(attributes.get("name")));
        }

        public String displayName(String fallback) {
            return name != null && !name.isBlank() ? name.trim() : fallback;
        }

        private static String asString(Object value) {
            return value == null ? null : value.toString();
        }
    }
}
