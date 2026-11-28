package org.example.healthcare.security;

import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.AuthProvider;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.security.oauth.OAuth2AccountService.GoogleUserInfo;
import org.example.healthcare.security.oauth.OAuth2AccountService;
import org.example.healthcare.service.PatientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuth2AccountServiceTest {

    @Mock private AppUserRepository userRepository;
    @Mock private PatientService patientService;
    @Mock private AppUserDetailsService userDetailsService;

    private OAuth2AccountService service;
    private final GoogleUserInfo google = new GoogleUserInfo("google-123", "Jane@Gmail.com", true, "Jane Roe");

    @BeforeEach
    void setUp() {
        service = new OAuth2AccountService(userRepository, patientService, userDetailsService,
                Clock.fixed(Instant.parse("2031-01-06T07:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void newGoogleUser_isRegisteredAsPatient() {
        when(userRepository.findByProviderId("google-123")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("jane@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userDetailsService.principalOf(any(AppUser.class))).thenReturn(principal(Role.PATIENT));

        service.loginWithGoogle(google);

        ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(Role.PATIENT);
        assertThat(saved.getValue().getAuthProvider()).isEqualTo(AuthProvider.GOOGLE);
        assertThat(saved.getValue().getProviderId()).isEqualTo("google-123");
        assertThat(saved.getValue().getPasswordHash()).isNull();
        assertThat(saved.getValue().getEmail()).isEqualTo("jane@gmail.com");
        verify(patientService).createProfileForAccount(any(AppUser.class), isNull(), isNull(), isNull(), eq(true));
    }

    @Test
    void existingAccountWithTheSameVerifiedEmail_isLinked_notDuplicated() {
        AppUser existing = account(Role.NURSE, null, true);
        when(userRepository.findByProviderId("google-123")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("jane@gmail.com")).thenReturn(Optional.of(existing));
        when(userDetailsService.principalOf(existing)).thenReturn(principal(Role.NURSE));

        AuthenticatedUser user = service.loginWithGoogle(google);

        assertThat(existing.getProviderId()).isEqualTo("google-123");
        assertThat(existing.getRole()).isEqualTo(Role.NURSE);
        assertThat(user.role()).isEqualTo(Role.NURSE);
        verify(userRepository, never()).save(any());
        verify(patientService, never()).createProfileForAccount(any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void unverifiedGoogleEmail_isRefused() {
        GoogleUserInfo unverified = new GoogleUserInfo("google-123", "jane@gmail.com", false, "Jane");
        assertThatThrownBy(() -> service.loginWithGoogle(unverified))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessageContaining("not verified");
        verifyNoInteractions(userRepository);
    }

    @Test
    void emailLinkedToAnotherGoogleAccount_isRefused() {
        when(userRepository.findByProviderId("google-123")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("jane@gmail.com")).thenReturn(Optional.of(account(Role.PATIENT, "google-999", true)));
        assertThatThrownBy(() -> service.loginWithGoogle(google)).isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void deactivatedAccount_cannotLogInWithGoogle() {
        when(userRepository.findByProviderId("google-123")).thenReturn(Optional.of(account(Role.PATIENT, "google-123", false)));
        assertThatThrownBy(() -> service.loginWithGoogle(google))
                .isInstanceOf(OAuth2AuthenticationException.class)
                .hasMessageContaining("deactivated");
    }

    @Test
    void googleUserInfo_readsVerifiedFlagGivenAsText() {
        GoogleUserInfo info = GoogleUserInfo.from(Map.of("sub", "1", "email", "a@b.com", "email_verified", "true"));
        assertThat(info.emailVerified()).isTrue();
        assertThat(info.displayName("fallback")).isEqualTo("fallback");
    }

    private static AppUser account(Role role, String providerId, boolean enabled) {
        AppUser user = new AppUser();
        user.setUserId(5L);
        user.setEmail("jane@gmail.com");
        user.setFullName("Jane Roe");
        user.setRole(role);
        user.setProviderId(providerId);
        user.setEnabled(enabled);
        return user;
    }

    private static AuthenticatedUser principal(Role role) {
        return new AuthenticatedUser(5L, "Jane Roe", "jane@gmail.com", null, role, true, null, null, null, Map.of());
    }
}
