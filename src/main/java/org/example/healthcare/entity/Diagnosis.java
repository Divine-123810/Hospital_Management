package org.example.healthcare.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "diagnoses")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Diagnosis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long diagnosisId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consultation_id", nullable = false)
    @JsonBackReference("consultation-diagnoses")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Consultation consultation;

    @Column(length = 10)
    private String code;

    @Column(nullable = false, length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private DiagnosisSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DiagnosisStatus status = DiagnosisStatus.ACTIVE;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private LocalDateTime diagnosedAt;

    private LocalDateTime resolvedAt;

    public enum DiagnosisSeverity {

        MILD, MODERATE, SEVERE, CRITICAL
    }

    public enum DiagnosisStatus {

        ACTIVE, RESOLVED
    }
}
