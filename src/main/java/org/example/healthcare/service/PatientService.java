package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.request.PatientRegistrationRequest;
import org.example.healthcare.dto.request.PatientSelfUpdateRequest;
import org.example.healthcare.dto.request.PatientUpdateRequest;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.dto.response.PatientResponse;
import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.AuthProvider;
import org.example.healthcare.entity.Doctor;
import org.example.healthcare.entity.Patient.Gender;
import org.example.healthcare.entity.Patient;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.exception.GlobalExceptionHandler.DuplicateResourceException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.mapper.PatientMapper;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.security.AccessGuard;
import org.example.healthcare.security.AuthenticatedUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Year;
import java.util.Map;
import java.util.Objects;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.example.healthcare.entity.Appointment;
import org.example.healthcare.entity.Appointment.AppointmentStatus;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PatientService {

    static final Map<String, String> SORTABLE = Map.of(
            "name", "patientName",
            "patientNumber", "patientNumber",
            "dateOfBirth", "dateOfBirth",
            "createdAt", "createdAt",
            "email", "email");

    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final AppUserRepository userRepository;
    private final PatientMapper patientMapper;
    private final PasswordEncoder passwordEncoder;
    private final AccessGuard access;
    private final Clock clock;

    @Transactional(rollbackFor = Exception.class)
    public PatientResponse register(PatientRegistrationRequest request) {
        String email = UserService.normalizeEmail(request.getEmail());
        String nationalId = request.getNationalId().trim();
        if (patientRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("A patient with email " + email + " already exists");
        }
        if (patientRepository.existsByNationalId(nationalId)) {
            throw new DuplicateResourceException("A patient with this national ID already exists");
        }
        boolean withLogin = request.getPassword() != null && !request.getPassword().isBlank();
        if (withLogin && userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account with email " + email + " already exists");
        }

        Patient patient = patientMapper.toEntity(request);
        patient.setPatientName(request.getFullName().trim());
        patient.setEmail(email);
        patient.setNationalId(nationalId);
        patient.setPatientNumber(nextPatientNumber());
        if (request.getPrimaryDoctorId() != null) {
            patient.setPrimaryDoctor(activeDoctor(request.getPrimaryDoctorId()));
        }
        if (withLogin) {
            AppUser account = new AppUser();
            account.setFullName(patient.getPatientName());
            account.setEmail(email);
            account.setPasswordHash(passwordEncoder.encode(request.getPassword()));
            account.setPhone(request.getPhone());
            account.setRole(Role.PATIENT);
            account.setAuthProvider(AuthProvider.LOCAL);
            account.setEnabled(true);
            patient.setUser(userRepository.save(account));
        }
        return patientMapper.toResponse(patientRepository.save(patient));
    }

    @Transactional(rollbackFor = Exception.class)
    public Patient createProfileForAccount(AppUser account, Gender gender, LocalDate dateOfBirth, String phone,
                                           boolean emailVerified) {
        var existing = patientRepository.findFirstByEmailIgnoreCase(account.getEmail());
        if (existing.isPresent()) {
            Patient patient = existing.get();
            if (emailVerified && patient.getUser() == null) {
                patient.setUser(account);
                return patient;
            }
            throw new DuplicateResourceException("A patient record with this email already exists. Sign in with Google "
                    + "using this email, or ask the front desk to create your login.");
        }
        Patient patient = new Patient();
        patient.setPatientNumber(nextPatientNumber());
        patient.setUser(account);
        patient.setPatientName(account.getFullName());
        patient.setEmail(account.getEmail());
        patient.setGender(gender);
        patient.setDateOfBirth(dateOfBirth);
        patient.setPhone(phone);
        return patientRepository.save(patient);
    }

    public PatientResponse get(Long id) {
        return patientMapper.toResponse(findWithDoctor(id));
    }

    public PatientResponse getByPatientNumber(String patientNumber) {
        Patient patient = patientRepository.findByPatientNumber(patientNumber.trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("No patient has number " + patientNumber));
        if (!access.canViewPatient(patient.getPatientId())) {
            throw new AccessDeniedException("Not your patient");
        }
        return patientMapper.toResponse(patient);
    }

    public PatientResponse getOwn(AuthenticatedUser user) {
        if (user.patientId() == null) {
            throw new ResourceNotFoundException("This account has no patient record");
        }
        return get(user.patientId());
    }

    public PageResponse<PatientResponse> list(String name, Long doctorId, PageParams params, AuthenticatedUser viewer) {
        Specification<Patient> spec = (root, query, cb) -> cb.conjunction();
        if (name != null && !name.isBlank()) {
            spec = spec.and(PatientSpecifications.nameContains(name));
        }
        if (viewer.role() == Role.DOCTOR) {
            spec = spec.and(PatientSpecifications.assignedToDoctor(viewer.doctorId()));
        } else if (viewer.role() == Role.NURSE) {
            spec = spec.and(viewer.departmentId() == null
                    ? PatientSpecifications.none()
                    : PatientSpecifications.inDepartment(viewer.departmentId()));
        } else if (doctorId != null) {
            spec = spec.and(PatientSpecifications.primaryDoctor(doctorId));
        }
        return PageResponse.from(patientRepository.findAll(spec, params.toPageable(SORTABLE, "name", "patientId"))
                .map(patientMapper::toResponse));
    }

    @Transactional(rollbackFor = Exception.class)
    public PatientResponse update(Long id, PatientUpdateRequest request) {
        Patient patient = findWithDoctor(id);
        String nationalId = request.getNationalId().trim();
        if (patientRepository.existsByNationalIdAndPatientIdNot(nationalId, id)) {
            throw new DuplicateResourceException("Another patient already has this national ID");
        }
        patientMapper.updateEntity(request, patient);
        patient.setPatientName(request.getFullName().trim());
        patient.setNationalId(nationalId);
        if (patient.getUser() != null) {
            patient.getUser().setFullName(patient.getPatientName());
        }
        return patientMapper.toResponse(patient);
    }

    @Transactional(rollbackFor = Exception.class)
    public PatientResponse updateOwn(AuthenticatedUser user, PatientSelfUpdateRequest request) {
        if (user.patientId() == null) {
            throw new ResourceNotFoundException("This account has no patient record");
        }
        Patient patient = findWithDoctor(user.patientId());
        if (request.getPhone() != null) {
            patient.setPhone(request.getPhone());
        }
        if (request.getAddress() != null) {
            patient.setAddress(request.getAddress());
        }
        if (request.getEmergencyContactName() != null) {
            patient.setEmergencyContactName(request.getEmergencyContactName());
        }
        if (request.getEmergencyContactPhone() != null) {
            patient.setEmergencyContactPhone(request.getEmergencyContactPhone());
        }
        patient.setGender(fillOnce("Gender", patient.getGender(), request.getGender()));
        patient.setDateOfBirth(fillOnce("Date of birth", patient.getDateOfBirth(), request.getDateOfBirth()));
        return patientMapper.toResponse(patient);
    }

    @Transactional(rollbackFor = Exception.class)
    public PatientResponse assignPrimaryDoctor(Long id, Long doctorId) {
        Patient patient = findWithDoctor(id);
        patient.setPrimaryDoctor(doctorId == null ? null : activeDoctor(doctorId));
        return patientMapper.toResponse(patient);
    }

    public void ensureExists(Long patientId) {
        if (!patientRepository.existsById(patientId)) {
            throw new ResourceNotFoundException("Patient", patientId);
        }
    }

    String nextPatientNumber() {
        return "PAT-%d-%06d".formatted(Year.now(clock).getValue(), patientRepository.nextPatientNumber());
    }

    private static <T> T fillOnce(String field, T current, T requested) {
        if (requested == null || Objects.equals(current, requested)) {
            return current;
        }
        if (current != null) {
            throw new BusinessRuleException(field + " is already recorded; please ask the front desk to correct it");
        }
        return requested;
    }

    private Doctor activeDoctor(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", doctorId));
        if (!doctor.isActive()) {
            throw new BusinessRuleException("Doctor " + doctor.getFullName() + " is not active");
        }
        return doctor;
    }

    private Patient findWithDoctor(Long id) {
        return patientRepository.findWithDoctorById(id).orElseThrow(() -> new ResourceNotFoundException("Patient", id));
    }

    static final class PatientSpecifications {

        private PatientSpecifications() {
        }

        static Specification<Patient> nameContains(String name) {
            String like = "%" + name.trim().toLowerCase() + "%";
            return (root, query, cb) -> cb.like(cb.lower(root.get("patientName")), like);
        }

        static Specification<Patient> primaryDoctor(Long doctorId) {
            return (root, query, cb) -> cb.equal(root.get("primaryDoctor").get("doctorId"), doctorId);
        }

        static Specification<Patient> assignedToDoctor(Long doctorId) {
            return (root, query, cb) -> {
                Join<Patient, Doctor> primary = root.join("primaryDoctor", JoinType.LEFT);
                Subquery<Long> appointment = query.subquery(Long.class);
                Root<Appointment> a = appointment.from(Appointment.class);
                appointment.select(a.get("appointmentId")).where(
                        cb.equal(a.get("patient"), root),
                        cb.equal(a.get("doctor").get("doctorId"), doctorId),
                        cb.not(a.get("status").in(AppointmentStatus.NOT_A_RELATIONSHIP)));
                return cb.or(cb.equal(primary.get("doctorId"), doctorId), cb.exists(appointment));
            };
        }

        static Specification<Patient> inDepartment(Long departmentId) {
            return (root, query, cb) -> {
                Join<Patient, Doctor> primary = root.join("primaryDoctor", JoinType.LEFT);
                Subquery<Long> appointment = query.subquery(Long.class);
                Root<Appointment> a = appointment.from(Appointment.class);
                appointment.select(a.get("appointmentId")).where(
                        cb.equal(a.get("patient"), root),
                        cb.equal(a.get("doctor").get("department").get("departmentId"), departmentId),
                        cb.not(a.get("status").in(AppointmentStatus.NOT_A_RELATIONSHIP)));
                return cb.or(cb.equal(primary.get("department").get("departmentId"), departmentId), cb.exists(appointment));
            };
        }

        static Specification<Patient> none() {
            return (root, query, cb) -> cb.disjunction();
        }
    }
}
