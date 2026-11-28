package org.example.healthcare.service;

import lombok.extern.slf4j.Slf4j;
import org.example.healthcare.dto.request.PageParams;
import org.example.healthcare.dto.response.AuditLogResponse;
import org.example.healthcare.dto.response.PageResponse;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.entity.AuditLog;
import org.example.healthcare.entity.AppUser.Role;
import org.example.healthcare.repository.AuditLogRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@Service
public class AuditService {

    static final Map<String, String> SORTABLE = Map.of("occurredAt", "occurredAt", "action", "action");

    private final AuditLogRepository auditLogRepository;
    private final TransactionTemplate newTransaction;
    private final Clock clock;

    public AuditService(AuditLogRepository auditLogRepository, PlatformTransactionManager transactionManager, Clock clock) {
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void record(AuditLog entry) {
        try {
            entry.setOccurredAt(LocalDateTime.now(clock));
            if (entry.getDetails() != null && entry.getDetails().length() > 500) {
                entry.setDetails(entry.getDetails().substring(0, 500));
            }
            newTransaction.executeWithoutResult(status -> auditLogRepository.save(entry));
        } catch (RuntimeException e) {
            log.warn("Could not write audit entry {} {}: {}", entry.getAction(), entry.getPath(), e.getMessage());
        }
    }

    public void event(AuditAction action, Long userId, String email, Role role, String details) {
        AuditLog entry = new AuditLog();
        entry.setAction(action);
        entry.setUserId(userId);
        entry.setUserEmail(email);
        entry.setUserRole(role);
        entry.setDetails(details);
        record(entry);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(Long userId, Long patientId, AuditAction action, String resourceType,
                                                 LocalDateTime from, LocalDateTime to, PageParams params) {
        if (params.getSortBy() == null || params.getSortBy().isBlank()) {
            params.setSortBy("occurredAt");
            params.setDirection("desc");
        }
        Specification<AuditLog> spec = (root, query, cb) -> cb.conjunction();
        if (userId != null) {
            Specification<AuditLog> byUser = (root, query, cb) -> cb.equal(root.get("userId"), userId);
            spec = spec.and(byUser);
        }
        if (patientId != null) {
            Specification<AuditLog> byPatient = (root, query, cb) -> cb.equal(root.get("patientId"), patientId);
            spec = spec.and(byPatient);
        }
        if (action != null) {
            Specification<AuditLog> byAction = (root, query, cb) -> cb.equal(root.get("action"), action);
            spec = spec.and(byAction);
        }
        if (resourceType != null && !resourceType.isBlank()) {
            String type = resourceType.trim().toLowerCase();
            Specification<AuditLog> byType = (root, query, cb) -> cb.equal(root.get("resourceType"), type);
            spec = spec.and(byType);
        }
        if (from != null) {
            Specification<AuditLog> notBefore = (root, query, cb) ->
                    cb.greaterThanOrEqualTo(root.<LocalDateTime>get("occurredAt"), from);
            spec = spec.and(notBefore);
        }
        if (to != null) {
            Specification<AuditLog> notAfter = (root, query, cb) ->
                    cb.lessThanOrEqualTo(root.<LocalDateTime>get("occurredAt"), to);
            spec = spec.and(notAfter);
        }
        return PageResponse.from(auditLogRepository.findAll(spec, params.toPageable(SORTABLE, "occurredAt", "auditId"))
                .map(AuditLogResponse::from));
    }
}
