package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.request.RoleAssignmentRequest;
import org.example.healthcare.dto.request.StaffCreateRequest;
import org.example.healthcare.dto.request.UserUpdateRequest;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.dto.response.RoleResponse;
import org.example.healthcare.dto.response.UserResponse;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.AuthProvider;
import org.example.healthcare.entity.Department;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.exception.GlobalExceptionHandler.BadRequestException;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.exception.GlobalExceptionHandler.DuplicateResourceException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.mapper.UserMapper;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.DepartmentRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.repository.RefreshTokenRepository;
import org.example.healthcare.security.AuthenticatedUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    static final Map<String, String> SORTABLE = Map.of(
            "fullName", "fullName",
            "email", "email",
            "role", "role",
            "createdAt", "createdAt",
            "lastLoginAt", "lastLoginAt");

    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    @Transactional(rollbackFor = Exception.class)
    public UserResponse createStaff(StaffCreateRequest request) {
        if (!Role.STAFF_ROLES.contains(request.getRole())) {
            throw new BadRequestException("Staff role must be ADMIN, NURSE or RECEPTIONIST. Doctors are registered with "
                    + "POST /api/doctors and patients with POST /api/patients.");
        }
        String email = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account with email " + email + " already exists");
        }
        AppUser user = new AppUser();
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        user.setRole(request.getRole());
        user.setAuthProvider(AuthProvider.LOCAL);
        user.setEnabled(true);
        user.setDepartment(resolveDepartment(request.getRole(), request.getDepartmentId(), null));
        return userMapper.toResponse(userRepository.save(user));
    }

    public PageResponse<UserResponse> list(Role role, Boolean enabled, String search, PageParams params) {
        Specification<AppUser> spec = (root, query, cb) -> cb.conjunction();
        if (role != null) {
            Specification<AppUser> byRole = (root, query, cb) -> cb.equal(root.get("role"), role);
            spec = spec.and(byRole);
        }
        if (enabled != null) {
            Specification<AppUser> byEnabled = (root, query, cb) -> cb.equal(root.get("enabled"), enabled);
            spec = spec.and(byEnabled);
        }
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim().toLowerCase() + "%";
            Specification<AppUser> bySearch = (root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("fullName")), like),
                    cb.like(cb.lower(root.get("email")), like));
            spec = spec.and(bySearch);
        }
        return PageResponse.from(userRepository.findAll(spec, params.toPageable(SORTABLE, "fullName", "userId"))
                .map(userMapper::toResponse));
    }

    public UserResponse get(Long id) {
        return userMapper.toResponse(findOrThrow(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public UserResponse update(Long id, UserUpdateRequest request) {
        AppUser user = findOrThrow(id);
        user.setFullName(request.getFullName().trim());
        user.setPhone(request.getPhone());
        if (user.getRole() == Role.NURSE || user.getRole() == Role.RECEPTIONIST) {
            user.setDepartment(resolveDepartment(user.getRole(), request.getDepartmentId(), user.getDepartment()));
        }
        syncProfileName(user);
        return userMapper.toResponse(user);
    }

    @Transactional(rollbackFor = Exception.class)
    public UserResponse setEnabled(Long id, boolean enabled, AuthenticatedUser actor) {
        AppUser user = findOrThrow(id);
        if (!enabled && user.getUserId().equals(actor.userId())) {
            throw new BusinessRuleException("You cannot deactivate your own account");
        }
        if (!enabled && user.getRole() == Role.ADMIN && user.isEnabled()
                && userRepository.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw new BusinessRuleException("This is the last active admin; activate or create another admin first");
        }
        user.setEnabled(enabled);
        if (!enabled) {
            user.invalidateAllTokens();
        }
        if (user.getRole() == Role.DOCTOR) {
            doctorRepository.findIdByUserId(user.getUserId())
                    .flatMap(doctorRepository::findById)
                    .ifPresent(doctor -> doctor.setActive(enabled));
        }
        UserResponse response = userMapper.toResponse(user);
        if (!enabled) {
            refreshTokenRepository.revokeAllForUser(user.getUserId(), java.time.LocalDateTime.now());
        }
        return response;
    }

    @Transactional(rollbackFor = Exception.class)
    public UserResponse changeRole(Long id, RoleAssignmentRequest request, AuthenticatedUser actor) {
        AppUser user = findOrThrow(id);
        Role newRole = request.getRole();
        if (user.getUserId().equals(actor.userId())) {
            throw new BusinessRuleException("You cannot change your own role");
        }
        if (!Role.STAFF_ROLES.contains(user.getRole()) || !Role.STAFF_ROLES.contains(newRole)) {
            throw new BusinessRuleException("Only staff roles (ADMIN, NURSE, RECEPTIONIST) can be assigned here. "
                    + "Doctor and patient accounts are linked to their medical profiles.");
        }
        if (user.getRole() == newRole) {
            return userMapper.toResponse(user);
        }
        if (user.getRole() == Role.ADMIN && user.isEnabled() && userRepository.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw new BusinessRuleException("This is the last active admin; create another admin first");
        }
        user.setDepartment(resolveDepartment(newRole, request.getDepartmentId(), user.getDepartment()));
        user.setRole(newRole);
        return userMapper.toResponse(user);
    }

    @Transactional(rollbackFor = Exception.class)
    public UserResponse unlock(Long id) {
        AppUser user = findOrThrow(id);
        user.setLockedUntil(null);
        user.setFailedLoginAttempts(0);
        return userMapper.toResponse(user);
    }

    public List<RoleResponse> roles() {
        return Arrays.stream(Role.values())
                .map(role -> new RoleResponse(role, role.getDescription(), Role.STAFF_ROLES.contains(role)))
                .toList();
    }

    private Department resolveDepartment(Role role, Long departmentId, Department current) {
        if (role == Role.ADMIN) {
            return null;
        }
        if (departmentId != null) {
            Department department = departmentRepository.findById(departmentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Department", departmentId));
            if (!department.isActive()) {
                throw new BusinessRuleException("Department '" + department.getName() + "' is not active");
            }
            return department;
        }
        if (role == Role.NURSE && current == null) {
            throw new BadRequestException("A nurse must belong to a department: send departmentId");
        }
        return current;
    }

    private void syncProfileName(AppUser user) {
        if (user.getRole() == Role.DOCTOR) {
            doctorRepository.findIdByUserId(user.getUserId()).flatMap(doctorRepository::findById)
                    .ifPresent(doctor -> doctor.setFullName(user.getFullName()));
        } else if (user.getRole() == Role.PATIENT) {
            patientRepository.findIdByUserId(user.getUserId()).flatMap(patientRepository::findById)
                    .ifPresent(patient -> patient.setPatientName(user.getFullName()));
        }
    }

    private AppUser findOrThrow(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
