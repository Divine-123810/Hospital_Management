package org.example.healthcare.service;

import lombok.extern.slf4j.Slf4j;
import org.example.healthcare.dto.response.PasswordResetRequestResponse;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.entity.PasswordResetToken;
import org.example.healthcare.exception.GlobalExceptionHandler.BadRequestException;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.PasswordResetTokenRepository;
import org.example.healthcare.service.RefreshTokenService.TokenHasher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
public class PasswordResetService {

    private static final String ANSWER = "If an account exists for this email, a password reset link has been sent.";

    private final AppUserRepository userRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final Clock clock;
    private final long validMinutes;
    private final boolean exposeToken;

    public PasswordResetService(AppUserRepository userRepository, PasswordResetTokenRepository resetTokenRepository,
                                RefreshTokenService refreshTokenService, PasswordEncoder passwordEncoder,
                                AuditService auditService, Clock clock,
                                @Value("${app.password-reset.valid-minutes:30}") long validMinutes,
                                @Value("${app.password-reset.expose-token:false}") boolean exposeToken) {
        this.userRepository = userRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.refreshTokenService = refreshTokenService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.clock = clock;
        this.validMinutes = validMinutes;
        this.exposeToken = exposeToken;
    }

    @Transactional(rollbackFor = Exception.class)
    public PasswordResetRequestResponse request(String rawEmail) {
        String email = UserService.normalizeEmail(rawEmail);
        Optional<AppUser> account = userRepository.findByEmail(email).filter(AppUser::isEnabled);
        if (account.isEmpty()) {
            return new PasswordResetRequestResponse(ANSWER, null, validMinutes);
        }
        AppUser user = account.get();
        LocalDateTime now = LocalDateTime.now(clock);
        resetTokenRepository.invalidateOpenTokens(user.getUserId(), now);
        String raw = TokenHasher.newToken();
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(TokenHasher.sha256(raw));
        token.setCreatedAt(now);
        token.setExpiresAt(now.plusMinutes(validMinutes));
        resetTokenRepository.save(token);

        log.info("Password reset requested for {}. Reset token (would be emailed): {}", email, raw);
        auditService.event(AuditAction.PASSWORD_RESET, user.getUserId(), user.getEmail(), user.getRole(), "Reset requested");
        return new PasswordResetRequestResponse(ANSWER, exposeToken ? raw : null, validMinutes);
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(String rawToken, String newPassword) {
        LocalDateTime now = LocalDateTime.now(clock);
        PasswordResetToken token = resetTokenRepository.findByTokenHash(TokenHasher.sha256(rawToken))
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(now))
                .orElseThrow(() -> new BadRequestException("This reset link is invalid, already used or expired"));
        AppUser user = token.getUser();
        token.setUsedAt(now);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.invalidateAllTokens();
        refreshTokenService.revokeAll(user.getUserId());
        auditService.event(AuditAction.PASSWORD_RESET, user.getUserId(), user.getEmail(), user.getRole(), "Password changed by reset link");
    }
}
