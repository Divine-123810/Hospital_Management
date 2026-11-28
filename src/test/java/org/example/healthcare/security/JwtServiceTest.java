package org.example.healthcare.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.example.healthcare.entity.AppUser.Role;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-123456";
    private final AuthenticatedUser user = new AuthenticatedUser(1L, "Grace", "grace@mail.com", null, Role.NURSE,
            true, null, null, 3L, Map.of());

    @Test
    void tokenCarriesTheEmail() {
        JwtService jwt = new JwtService(SECRET, 60);
        assertThat(jwt.extractEmail(jwt.generateToken(user))).isEqualTo("grace@mail.com");
        assertThat(jwt.validitySeconds()).isEqualTo(3600);
    }

    @Test
    void tamperedToken_isRejected() {
        JwtService jwt = new JwtService(SECRET, 60);
        String token = jwt.generateToken(user);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");
        assertThatThrownBy(() -> jwt.extractEmail(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithAnotherSecret_isRejected() {
        String foreign = new JwtService("another-secret-another-secret-12345678", 60).generateToken(user);
        assertThatThrownBy(() -> new JwtService(SECRET, 60).extractEmail(foreign)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredToken_isRejected() {
        JwtService alreadyExpired = new JwtService(SECRET, -1);
        String token = alreadyExpired.generateToken(user);
        assertThatThrownBy(() -> alreadyExpired.extractEmail(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void shortSecret_isRefusedAtStartUp() {
        assertThatThrownBy(() -> new JwtService("too-short", 60)).isInstanceOf(IllegalStateException.class);
    }
}
