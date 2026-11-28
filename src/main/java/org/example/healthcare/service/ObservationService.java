package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.ObservationRequest;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.response.ObservationResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.entity.Observation;
import org.example.healthcare.entity.Observation.ObservationType;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.mapper.MedicalRecordMapper;
import org.example.healthcare.repository.AppUserRepository;
import org.example.healthcare.repository.ObservationRepository;
import org.example.healthcare.repository.PatientRepository;
import org.example.healthcare.security.AuthenticatedUser;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ObservationService {

    static final Map<String, String> SORTABLE = Map.of("recordedAt", "recordedAt", "type", "type");

    private final ObservationRepository observationRepository;
    private final PatientRepository patientRepository;
    private final AppUserRepository userRepository;
    private final MedicalRecordMapper mapper;
    private final Clock clock;

    @Transactional(rollbackFor = Exception.class)
    public ObservationResponse record(Long patientId, ObservationRequest request, AuthenticatedUser recorder) {
        Observation observation = mapper.toEntity(request);
        observation.setPatient(patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", patientId)));
        observation.setRecordedBy(userRepository.getReferenceById(recorder.userId()));
        observation.setRecordedAt(LocalDateTime.now(clock));
        observation.setSuperseded(false);
        return mapper.toResponse(observationRepository.save(observation));
    }

    @Transactional(rollbackFor = Exception.class)
    public ObservationResponse correct(Long observationId, ObservationRequest request, AuthenticatedUser recorder) {
        Observation previous = observationRepository.findWithDetailsById(observationId)
                .orElseThrow(() -> new ResourceNotFoundException("Observation", observationId));
        if (previous.isSuperseded()) {
            throw new BusinessRuleException("This observation was already corrected; correct the latest version instead");
        }
        if (previous.getType() != request.getType()) {
            throw new BusinessRuleException("A correction must keep the same type (" + previous.getType()
                    + "); record a new observation for a different type");
        }
        Observation correction = mapper.toEntity(request);
        correction.setPatient(previous.getPatient());
        correction.setRecordedBy(userRepository.getReferenceById(recorder.userId()));
        correction.setRecordedAt(LocalDateTime.now(clock));
        correction.setSupersedes(previous);
        correction.setSuperseded(false);
        previous.setSuperseded(true);
        return mapper.toResponse(observationRepository.save(correction));
    }

    public PageResponse<ObservationResponse> list(Long patientId, ObservationType type, boolean includeSuperseded,
                                                  PageParams params) {
        if (!patientRepository.existsById(patientId)) {
            throw new ResourceNotFoundException("Patient", patientId);
        }
        if (params.getSortBy() == null || params.getSortBy().isBlank()) {
            params.setSortBy("recordedAt");
            params.setDirection("desc");
        }
        Specification<Observation> spec = (root, query, cb) -> cb.equal(root.get("patient").get("patientId"), patientId);
        if (type != null) {
            Specification<Observation> byType = (root, query, cb) -> cb.equal(root.get("type"), type);
            spec = spec.and(byType);
        }
        if (!includeSuperseded) {
            Specification<Observation> current = (root, query, cb) -> cb.isFalse(root.get("superseded"));
            spec = spec.and(current);
        }
        return PageResponse.from(observationRepository.findAll(spec, params.toPageable(SORTABLE, "recordedAt", "observationId"))
                .map(mapper::toResponse));
    }
}
