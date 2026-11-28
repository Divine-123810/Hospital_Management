package org.example.healthcare.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import org.example.healthcare.entity.AppUser.Role;

@Entity
@Table(name = "audit_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long auditId;

    @Column(nullable = false)
    private LocalDateTime occurredAt;

    private Long userId;

    @Column(length = 100)
    private String userEmail;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Role userRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuditAction action;

    @Column(length = 10)
    private String httpMethod;

    @Column(length = 255)
    private String path;

    private Integer statusCode;

    @Column(length = 30)
    private String resourceType;

    private Long resourceId;

    private Long patientId;

    @Column(length = 45)
    private String ipAddress;

    @Column(length = 500)
    private String details;

    public enum AuditAction {

        VIEW, CREATE, UPDATE, DELETE, ACCESS_DENIED,
        LOGIN_SUCCESS, LOGIN_FAILURE, ACCOUNT_LOCKED, LOGOUT, TOKEN_REFRESH, PASSWORD_RESET, AUTOMATION
    }
}
