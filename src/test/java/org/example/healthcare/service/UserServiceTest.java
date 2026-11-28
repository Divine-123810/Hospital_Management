package org.example.healthcare.service;

import org.example.healthcare.dto.request.RoleAssignmentRequest;
import org.example.healthcare.dto.request.StaffCreateRequest;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.exception.GlobalExceptionHandler.BadRequestException;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.mapper.UserMapper;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.DepartmentRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.repository.RefreshTokenRepository;
import org.example.healthcare.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private AppUserRepository userRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private DoctorRepository doctorRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private UserService service;
    private final AuthenticatedUser actingAdmin = new AuthenticatedUser(1L, "Admin", "admin@mail.com", null,
            Role.ADMIN, true, null, null, null, Map.of());

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, departmentRepository, doctorRepository, patientRepository,
                refreshTokenRepository, passwordEncoder, Mappers.getMapper(UserMapper.class));
    }

    @Test
    void lastActiveAdmin_cannotBeDeactivated() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L, Role.ADMIN)));
        when(userRepository.countByRoleAndEnabledTrue(Role.ADMIN)).thenReturn(1L);
        assertThatThrownBy(() -> service.setEnabled(2L, false, actingAdmin))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("last active admin");
    }

    @Test
    void adminCannotDeactivateHimself() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1L, Role.ADMIN)));
        assertThatThrownBy(() -> service.setEnabled(1L, false, actingAdmin))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void doctorRole_cannotBeChangedHere() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(user(3L, Role.DOCTOR)));
        assertThatThrownBy(() -> service.changeRole(3L, new RoleAssignmentRequest(Role.ADMIN, null), actingAdmin))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void becomingANurse_requiresADepartment() {
        when(userRepository.findById(4L)).thenReturn(Optional.of(user(4L, Role.RECEPTIONIST)));
        assertThatThrownBy(() -> service.changeRole(4L, new RoleAssignmentRequest(Role.NURSE, null), actingAdmin))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("department");
    }

    @Test
    void receptionistCanBecomeAdmin() {
        when(userRepository.findById(4L)).thenReturn(Optional.of(user(4L, Role.RECEPTIONIST)));
        assertThat(service.changeRole(4L, new RoleAssignmentRequest(Role.ADMIN, null), actingAdmin).getRole())
                .isEqualTo(Role.ADMIN);
    }

    @Test
    void staffAccount_cannotBeADoctor() {
        StaffCreateRequest request = new StaffCreateRequest("Dr X", "x@mail.com", "Doctor@123", null, Role.DOCTOR, null);
        assertThatThrownBy(() -> service.createStaff(request)).isInstanceOf(BadRequestException.class);
    }

    private static AppUser user(Long id, Role role) {
        AppUser user = new AppUser();
        user.setUserId(id);
        user.setFullName("User " + id);
        user.setEmail("u" + id + "@mail.com");
        user.setRole(role);
        user.setEnabled(true);
        return user;
    }
}
