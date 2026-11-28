package org.example.healthcare.security;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppUserDetailsService implements UserDetailsService {

    private final AppUserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true, noRollbackFor = UsernameNotFoundException.class)
    public AuthenticatedUser loadUserByUsername(String email) throws UsernameNotFoundException {
        AppUser user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new UsernameNotFoundException("No account for " + email));
        return principalOf(user);
    }

    public AuthenticatedUser principalOf(AppUser user) {
        Long doctorId = user.getRole() == Role.DOCTOR
                ? doctorRepository.findIdByUserId(user.getUserId()).orElse(null) : null;
        Long patientId = user.getRole() == Role.PATIENT
                ? patientRepository.findIdByUserId(user.getUserId()).orElse(null) : null;
        return AuthenticatedUser.of(user, doctorId, patientId, LocalDateTime.now(clock));
    }
}
