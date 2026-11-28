package org.example.healthcare.service;

import org.example.healthcare.dto.request.PatientRegistrationRequest;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.Patient.Gender;
import org.example.healthcare.entity.Patient;
import org.example.healthcare.exception.GlobalExceptionHandler.DuplicateResourceException;
import org.example.healthcare.mapper.PatientMapper;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.security.AccessGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.*;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock private PatientRepository patientRepository;
    @Mock private DoctorRepository doctorRepository;
    @Mock private AppUserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AccessGuard access;

    private PatientService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(LocalDateTime.of(2031, 1, 6, 7, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new PatientService(patientRepository, doctorRepository, userRepository,
                Mappers.getMapper(PatientMapper.class), passwordEncoder, access, clock);
    }

    @Test
    void patientNumber_isYearPlusSixDigitSequence() {
        when(patientRepository.nextPatientNumber()).thenReturn(42L);
        assertThat(service.nextPatientNumber()).isEqualTo("PAT-2031-000042");
    }

    @Test
    void duplicateEmail_isRefused() {
        when(patientRepository.existsByEmailIgnoreCase("john@mail.com")).thenReturn(true);
        PatientRegistrationRequest request = new PatientRegistrationRequest("John Doe", Gender.MALE,
                LocalDate.of(1990, 5, 17), " John@Mail.com ", null, "1199080012345678", null, null, null, null, null, null);
        assertThatThrownBy(() -> service.register(request)).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void unverifiedSignUp_cannotClaimAnExistingRecord() {
        Patient existing = new Patient();
        when(patientRepository.findFirstByEmailIgnoreCase("john@mail.com")).thenReturn(Optional.of(existing));
        assertThatThrownBy(() -> service.createProfileForAccount(account(), null, null, null, false))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(existing.getUser()).isNull();
    }

    @Test
    void verifiedGoogleSignUp_linksTheExistingFrontDeskRecord() {
        Patient existing = new Patient();
        when(patientRepository.findFirstByEmailIgnoreCase("john@mail.com")).thenReturn(Optional.of(existing));
        AppUser account = account();
        assertThat(service.createProfileForAccount(account, null, null, null, true)).isSameAs(existing);
        assertThat(existing.getUser()).isSameAs(account);
    }

    @Test
    void newAccount_getsANewRecordWithANumber() {
        when(patientRepository.findFirstByEmailIgnoreCase("john@mail.com")).thenReturn(Optional.empty());
        when(patientRepository.nextPatientNumber()).thenReturn(7L);
        when(patientRepository.save(any(Patient.class))).thenAnswer(inv -> inv.getArgument(0));
        Patient created = service.createProfileForAccount(account(), Gender.MALE, LocalDate.of(1990, 1, 1), null, false);
        assertThat(created.getPatientNumber()).isEqualTo("PAT-2031-000007");
        assertThat(created.getPatientName()).isEqualTo("John Doe");
    }

    private static AppUser account() {
        AppUser account = new AppUser();
        account.setUserId(10L);
        account.setFullName("John Doe");
        account.setEmail("john@mail.com");
        return account;
    }
}
