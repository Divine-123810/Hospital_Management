package org.example.healthcare.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "prescriptions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Prescription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long prescriptionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consultation_id", nullable = false)
    @JsonBackReference("consultation-prescriptions")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Consultation consultation;

    @Column(nullable = false, length = 150)
    private String medicationName;

    @Column(nullable = false, length = 50)
    private String dosage;

    @Column(nullable = false, length = 50)
    private String frequency;

    @Column(length = 30)
    private String route;

    @Column(nullable = false)
    private Integer durationDays;

    @Column(length = 500)
    private String instructions;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private PrescriptionStatus status = PrescriptionStatus.ACTIVE;

    @Column(nullable = false)
    private LocalDateTime prescribedAt;

    private LocalDateTime discontinuedAt;

    @Column(length = 255)
    private String discontinuedReason;

    public enum PrescriptionStatus {

        ACTIVE, DISCONTINUED
    }
}
