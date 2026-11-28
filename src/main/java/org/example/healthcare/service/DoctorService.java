package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.AvailabilityRequest;
import org.example.healthcare.dto.request.AvailabilitySlotRequest;
import org.example.healthcare.dto.request.DoctorRegistrationRequest;
import org.example.healthcare.dto.request.DoctorUpdateRequest;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.response.AvailabilitySlotResponse;
import org.example.healthcare.dto.response.DoctorResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.AuthProvider;
import org.example.healthcare.entity.Department;
import org.example.healthcare.entity.Doctor;
import org.example.healthcare.entity.DoctorAvailability;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.exception.GlobalExceptionHandler.DuplicateResourceException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.mapper.DoctorMapper;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.DepartmentRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DoctorService {

    static final Map<String, String> SORTABLE = Map.of(
            "fullName", "fullName",
            "specialization", "specialization",
            "department", "department.name",
            "email", "email");

    private final DoctorRepository doctorRepository;
    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final DoctorMapper doctorMapper;

    @Transactional(rollbackFor = Exception.class)
    public DoctorResponse register(DoctorRegistrationRequest request) {
        String email = UserService.normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(email) || doctorRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with email " + email + " already exists");
        }
        if (doctorRepository.existsByLicenseNumberIgnoreCase(request.getLicenseNumber().trim())) {
            throw new DuplicateResourceException("A doctor with licence number " + request.getLicenseNumber() + " already exists");
        }
        Department department = request.getDepartmentId() == null ? null : activeDepartment(request.getDepartmentId());

        AppUser account = new AppUser();
        account.setFullName(doctorMapper.fullName(request.getFirstName(), request.getLastName()));
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        account.setPhone(request.getPhone());
        account.setRole(Role.DOCTOR);
        account.setAuthProvider(AuthProvider.LOCAL);
        account.setEnabled(true);
        userRepository.save(account);

        Doctor doctor = doctorMapper.toEntity(request);
        doctor.setUser(account);
        doctor.setDepartment(department);
        doctor.setActive(true);
        return doctorMapper.toResponse(doctorRepository.save(doctor));
    }

    public DoctorResponse get(Long id) {
        return doctorMapper.toResponse(findWithDetails(id));
    }

    public PageResponse<DoctorResponse> list(Long departmentId, String specialization, Boolean active, PageParams params) {
        Specification<Doctor> spec = (root, query, cb) -> cb.conjunction();
        if (departmentId != null) {
            Specification<Doctor> byDepartment = (root, query, cb) ->
                    cb.equal(root.get("department").get("departmentId"), departmentId);
            spec = spec.and(byDepartment);
        }
        if (specialization != null && !specialization.isBlank()) {
            String like = "%" + specialization.trim().toLowerCase() + "%";
            Specification<Doctor> bySpecialization = (root, query, cb) -> cb.like(cb.lower(root.get("specialization")), like);
            spec = spec.and(bySpecialization);
        }
        if (active != null) {
            Specification<Doctor> byActive = (root, query, cb) -> cb.equal(root.get("active"), active);
            spec = spec.and(byActive);
        }
        return PageResponse.from(doctorRepository.findAll(spec, params.toPageable(SORTABLE, "fullName", "doctorId"))
                .map(doctorMapper::toResponse));
    }

    @Transactional(rollbackFor = Exception.class)
    public DoctorResponse update(Long id, DoctorUpdateRequest request) {
        Doctor doctor = findWithDetails(id);
        doctorMapper.updateEntity(request, doctor);

        doctor.getUser().setFullName(doctor.getFullName());
        doctor.getUser().setPhone(doctor.getPhone());
        return doctorMapper.toResponse(doctor);
    }

    @Transactional(rollbackFor = Exception.class)
    public DoctorResponse assignDepartment(Long id, Long departmentId) {
        Doctor doctor = findWithDetails(id);
        doctor.setDepartment(activeDepartment(departmentId));
        return doctorMapper.toResponse(doctor);
    }

    public List<AvailabilitySlotResponse> getAvailability(Long id) {
        return doctorMapper.toSlotResponses(findOrThrow(id).getAvailability());
    }

    @Transactional(rollbackFor = Exception.class)
    public List<AvailabilitySlotResponse> replaceAvailability(Long id, AvailabilityRequest request) {
        Doctor doctor = findOrThrow(id);
        validateSlots(request.getSlots());
        List<DoctorAvailability> slots = request.getSlots().stream().map(doctorMapper::toSlot).toList();
        doctor.replaceAvailability(new ArrayList<>(slots));
        doctorRepository.flush();
        return doctorMapper.toSlotResponses(doctor.getAvailability());
    }

    static void validateSlots(List<AvailabilitySlotRequest> slots) {
        for (AvailabilitySlotRequest slot : slots) {
            if (!onHalfHour(slot.getStartTime()) || !onHalfHour(slot.getEndTime())) {
                throw new BusinessRuleException("Availability on " + slot.getDayOfWeek()
                        + " must start and end on the hour or half-hour");
            }
        }
        Map<DayOfWeek, List<AvailabilitySlotRequest>> byDay = slots.stream()
                .collect(Collectors.groupingBy(AvailabilitySlotRequest::getDayOfWeek));
        byDay.forEach((day, daySlots) -> {
            List<AvailabilitySlotRequest> sorted = daySlots.stream()
                    .sorted(Comparator.comparing(AvailabilitySlotRequest::getStartTime)).toList();
            for (int i = 1; i < sorted.size(); i++) {
                if (sorted.get(i).getStartTime().isBefore(sorted.get(i - 1).getEndTime())) {
                    throw new BusinessRuleException("Availability windows overlap on " + day);
                }
            }
        });
    }

    private static boolean onHalfHour(LocalTime time) {
        return time.getMinute() % 30 == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }

    private Department activeDepartment(Long departmentId) {
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department", departmentId));
        if (!department.isActive()) {
            throw new BusinessRuleException("Department '" + department.getName() + "' is not active");
        }
        return department;
    }

    private Doctor findWithDetails(Long id) {
        return doctorRepository.findWithDetailsById(id).orElseThrow(() -> new ResourceNotFoundException("Doctor", id));
    }

    private Doctor findOrThrow(Long id) {
        return doctorRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Doctor", id));
    }
}
