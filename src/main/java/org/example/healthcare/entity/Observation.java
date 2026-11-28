package org.example.healthcare.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "observations")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Observation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long observationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recorded_by_user_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private AppUser recordedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "observation_type", nullable = false, length = 20)
    private ObservationType type;

    @Column(name = "observed_value", nullable = false, length = 100)
    private String value;

    @Column(length = 20)
    private String unit;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private LocalDateTime recordedAt;

    @Column(nullable = false)
    private boolean superseded = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supersedes_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Observation supersedes;

    public enum ObservationType {

        BLOOD_PRESSURE, TEMPERATURE, PULSE, RESPIRATORY_RATE, OXYGEN_SATURATION,
        WEIGHT, HEIGHT, BLOOD_GLUCOSE, PAIN_SCORE, GENERAL_NOTE
    }
}
