package org.example.healthcare.repository;

import org.example.healthcare.entity.Consultation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ConsultationRepository extends JpaRepository<Consultation, Long> {

    boolean existsByAppointmentAppointmentId(Long appointmentId);

    long countByConsultationDateGreaterThanEqualAndConsultationDateLessThan(java.time.LocalDateTime from,
                                                                          java.time.LocalDateTime to);

    long countByDoctorDoctorIdAndConsultationDateGreaterThanEqualAndConsultationDateLessThan(
            Long doctorId, java.time.LocalDateTime from, java.time.LocalDateTime to);

    boolean existsByConsultationIdAndDoctorDoctorId(Long consultationId, Long doctorId);

    @Query("select c.patient.patientId from Consultation c where c.consultationId = :id")
    Optional<Long> findPatientIdById(@Param("id") Long consultationId);

    @Query("""
            select c from Consultation c
            join fetch c.patient join fetch c.doctor join fetch c.appointment
            where c.consultationId = :id
            """)
    Optional<Consultation> findWithDetailsById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"patient", "doctor", "appointment"})
    Page<Consultation> findByPatientPatientId(Long patientId, Pageable pageable);
}
