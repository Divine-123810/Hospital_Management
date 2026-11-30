package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.entity.AuditLog;
import org.example.healthcare.entity.AppUser.Role;

import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuditLogResponse(Long auditId,
                               LocalDateTime occurredAt,
                               Long userId,
                               String userEmail,
                               Role userRole,
                               AuditAction action,
                               String httpMethod,
                               String path,
                               Integer statusCode,
                               String resourceType,
                               Long resourceId,
                               Long patientId,
                               String ipAddress,
                               String details) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(log.getAuditId(), log.getOccurredAt(), log.getUserId(), log.getUserEmail(),
                log.getUserRole(), log.getAction(), log.getHttpMethod(), log.getPath(), log.getStatusCode(),
                log.getResourceType(), log.getResourceId(), log.getPatientId(), log.getIpAddress(), log.getDetails());
    }
}
