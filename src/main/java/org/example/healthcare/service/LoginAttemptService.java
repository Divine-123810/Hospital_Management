package org.example.healthcare.service;

import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class LoginAttemptService {

    private final AppUserRepository userRepository;
    private final AuditService auditService;
    private final Clock clock;
    private final int maxFailedLogins;
    private final Duration lockDuration;

    public LoginAttemptService(AppUserRepository userRepository, AuditService auditService, Clock clock,
                               @Value("${app.security.max-failed-logins:5}") int maxFailedLogins,
                               @Value("${app.security.lock-minutes:15}") long lockMinutes) {
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.clock = clock;
        this.maxFailedLogins = maxFailedLogins;
        this.lockDuration = Duration.ofMinutes(lockMinutes);
    }

    @Transactional(rollbackFor = Exception.class)
    public void loginFailed(String email) {
        userRepository.findByEmail(email).ifPresentOrElse(user -> {
            int attempts = user.getFailedLoginAttempts() + 1;
            if (attempts >= maxFailedLogins) {
                user.setLockedUntil(LocalDateTime.now(clock).plus(lockDuration));
                user.setFailedLoginAttempts(0);
                auditService.event(AuditAction.ACCOUNT_LOCKED, user.getUserId(), user.getEmail(), user.getRole(),
                        "Locked for " + lockDuration.toMinutes() + " minutes after " + attempts + " failed logins");
            } else {
                user.setFailedLoginAttempts(attempts);
                auditService.event(AuditAction.LOGIN_FAILURE, user.getUserId(), user.getEmail(), user.getRole(),
                        "Wrong password (" + attempts + "/" + maxFailedLogins + ")");
            }
        }, () -> auditService.event(AuditAction.LOGIN_FAILURE, null, email, null, "Unknown email"));
    }

    @Transactional(rollbackFor = Exception.class)
    public void loginSucceeded(AppUser user) {
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(LocalDateTime.now(clock));
        auditService.event(AuditAction.LOGIN_SUCCESS, user.getUserId(), user.getEmail(), user.getRole(), null);
    }
}
