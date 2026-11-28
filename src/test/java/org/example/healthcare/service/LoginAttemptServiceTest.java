package org.example.healthcare.service;

import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2031, 1, 6, 7, 0);

    @Mock private AppUserRepository userRepository;
    @Mock private AuditService auditService;

    private LoginAttemptService service;
    private AppUser user;

    @BeforeEach
    void setUp() {
        service = new LoginAttemptService(userRepository, auditService,
                Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC), 5, 15);
        user = new AppUser();
        user.setUserId(1L);
        user.setEmail("nurse@mail.com");
        user.setRole(Role.NURSE);
    }

    @Test
    void fifthWrongPassword_locksTheAccountFor15Minutes() {
        when(userRepository.findByEmail("nurse@mail.com")).thenReturn(Optional.of(user));
        for (int i = 0; i < 4; i++) {
            service.loginFailed("nurse@mail.com");
        }
        assertThat(user.getFailedLoginAttempts()).isEqualTo(4);
        assertThat(user.isLockedAt(NOW)).isFalse();

        service.loginFailed("nurse@mail.com");

        assertThat(user.isLockedAt(NOW)).isTrue();
        assertThat(user.getLockedUntil()).isEqualTo(NOW.plusMinutes(15));
        assertThat(user.isLockedAt(NOW.plusMinutes(16))).isFalse();
    }

    @Test
    void successfulLogin_resetsTheCounter() {
        user.setFailedLoginAttempts(3);
        service.loginSucceeded(user);
        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getLastLoginAt()).isEqualTo(NOW);
    }
}
