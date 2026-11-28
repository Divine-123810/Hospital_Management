package org.example.healthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "waiting_list_entries")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WaitingListEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long entryId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Doctor doctor;

    private LocalDate preferredDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private WaitingListStatus status = WaitingListStatus.WAITING;

    @Column(length = 255)
    private String notes;

    private LocalDateTime offeredStartTime;

    private LocalDateTime offerExpiresAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Appointment appointment;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public void clearOffer() {
        offeredStartTime = null;
        offerExpiresAt = null;
    }

    public enum WaitingListStatus {

        WAITING, OFFERED, BOOKED, CANCELLED
    }
}
