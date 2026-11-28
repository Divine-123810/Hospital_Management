package org.example.healthcare.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private static final String ISSUER = "hospital-management";
    private static final String VERSION_CLAIM = "ver";

    private final SecretKey signingKey;
    private final Duration validity;

    public record TokenClaims(String email, String jti, int tokenVersion, LocalDateTime expiresAt) {
    }

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-minutes:60}") long expirationMinutes) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("app.jwt.secret must be at least 32 characters (256 bits) long");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.validity = Duration.ofMinutes(expirationMinutes);
    }

    public String generateToken(AuthenticatedUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(ISSUER)
                .subject(user.email())
                .claim("userId", user.userId())
                .claim("role", user.role().name())
                .claim(VERSION_CLAIM, user.tokenVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(validity)))
                .signWith(signingKey)
                .compact();
    }

    public TokenClaims parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(ISSUER)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        Integer version = claims.get(VERSION_CLAIM, Integer.class);
        return new TokenClaims(claims.getSubject(), claims.getId(), version == null ? 0 : version,
                LocalDateTime.ofInstant(claims.getExpiration().toInstant(), ZoneId.systemDefault()));
    }

    public String extractEmail(String token) {
        return parse(token).email();
    }

    public long validitySeconds() {
        return validity.toSeconds();
    }
}
