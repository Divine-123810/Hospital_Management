package org.example.healthcare.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

@Entity
@Table(name = "appointments")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long appointmentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    @JsonBackReference("patient-appointments")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    @JsonBackReference("doctor-appointments")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Doctor doctor;

    @Column(nullable = false)
    private LocalDateTime startTime;

    @Column(nullable = false)
    private LocalDateTime endTime;

    @Column(length = 255)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private AppointmentStatus status = AppointmentStatus.REQUESTED;

    @Column(length = 255)
    private String statusReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private AppUser createdBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    public enum AppointmentStatus {

        REQUESTED, APPROVED, REJECTED, CANCELLED, COMPLETED, NO_SHOW;

        public static final Set<AppointmentStatus> ACTIVE = Collections.unmodifiableSet(EnumSet.of(REQUESTED, APPROVED));

        public static final Set<AppointmentStatus> NOT_A_RELATIONSHIP = Collections.unmodifiableSet(EnumSet.of(REJECTED));

        public boolean isActive() {
            return ACTIVE.contains(this);
        }

        public boolean canTransitionTo(AppointmentStatus next) {
            return switch (this) {
                case REQUESTED -> next == APPROVED || next == REJECTED || next == CANCELLED;
                case APPROVED -> next == COMPLETED || next == CANCELLED || next == NO_SHOW;
                case REJECTED, CANCELLED, COMPLETED, NO_SHOW -> false;
            };
        }
    }
}
