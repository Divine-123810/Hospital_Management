package org.example.healthcare.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "revoked_access_tokens")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RevokedAccessToken {

    @Id
    @Column(length = 36)
    private String jti;

    @Column(nullable = false)
    private LocalDateTime expiresAt;
}
