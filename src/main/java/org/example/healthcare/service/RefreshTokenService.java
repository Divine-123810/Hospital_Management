package org.example.healthcare.service;

import lombok.extern.slf4j.Slf4j;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.entity.RefreshToken;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Slf4j
@Service
public class RefreshTokenService {

    public record IssuedToken(String token, long expiresInSeconds) {
    }

    public record Rotation(AppUser user, IssuedToken next) {
    }

    private final RefreshTokenRepository refreshTokenRepository;
    private final AppUserRepository userRepository;
    private final AuditService auditService;
    private final Clock clock;
    private final Duration validity;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, AppUserRepository userRepository,
                               AuditService auditService, Clock clock,
                               @Value("${app.jwt.refresh-expiration-days:14}") long refreshDays) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.clock = clock;
        this.validity = Duration.ofDays(refreshDays);
    }

    @Transactional(rollbackFor = Exception.class)
    public IssuedToken issue(Long userId) {
        return save(userRepository.getReferenceById(userId)).getKey();
    }

    @Transactional(rollbackFor = Exception.class, noRollbackFor = BadCredentialsException.class)
    public Rotation rotate(String rawToken) {
        LocalDateTime now = LocalDateTime.now(clock);
        RefreshToken token = refreshTokenRepository.findByTokenHash(TokenHasher.sha256(rawToken))
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));
        AppUser user = token.getUser();
        if (token.getRevokedAt() != null && token.getReplacedById() == null) {
            throw new BadCredentialsException("This refresh token was revoked (logged out); please log in again");
        }
        if (token.getRevokedAt() != null) {
            user.invalidateAllTokens();
            refreshTokenRepository.revokeAllForUser(user.getUserId(), now);
            log.warn("Refresh token reuse detected for user {}: all sessions ended", user.getUserId());
            auditService.event(AuditAction.TOKEN_REFRESH, user.getUserId(), user.getEmail(), user.getRole(),
                    "Reuse of an old refresh token detected: all sessions ended");
            throw new BadCredentialsException("This refresh token was already used. For your safety all sessions "
                    + "were ended; please log in again.");
        }
        if (!token.getExpiresAt().isAfter(now)) {
            throw new BadCredentialsException("The refresh token has expired, please log in again");
        }
        if (!user.isEnabled() || user.isLockedAt(now)) {
            throw new BadCredentialsException("This account is deactivated or locked");
        }
        var replacement = save(user);
        token.setRevokedAt(now);
        token.setReplacedById(replacement.getValue().getTokenId());
        return new Rotation(user, replacement.getKey());
    }

    @Transactional(rollbackFor = Exception.class)
    public void revoke(String rawToken, Long userId) {
        refreshTokenRepository.findByTokenHash(TokenHasher.sha256(rawToken))
                .filter(t -> t.getUser().getUserId().equals(userId) && t.getRevokedAt() == null)
                .ifPresent(t -> t.setRevokedAt(LocalDateTime.now(clock)));
    }

    @Transactional(rollbackFor = Exception.class)
    public void revokeAll(Long userId) {
        refreshTokenRepository.revokeAllForUser(userId, LocalDateTime.now(clock));
    }

    private java.util.Map.Entry<IssuedToken, RefreshToken> save(AppUser user) {
        String raw = TokenHasher.newToken();
        LocalDateTime now = LocalDateTime.now(clock);
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(TokenHasher.sha256(raw));
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(validity));
        RefreshToken saved = refreshTokenRepository.save(token);
        return java.util.Map.entry(new IssuedToken(raw, validity.toSeconds()), saved);
    }

    public static final class TokenHasher {

        private static final SecureRandom RANDOM = new SecureRandom();

        private TokenHasher() {
        }

        public static String newToken() {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        }

        public static String sha256(String token) {
            try {
                byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
                return HexFormat.of().formatHex(digest);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("SHA-256 is not available", e);
            }
        }
    }
}
