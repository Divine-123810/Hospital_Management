package org.example.healthcare.repository;

import org.example.healthcare.entity.Prescription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {

    @Query("select p.consultation.doctor.doctorId from Prescription p where p.prescriptionId = :id")
    Optional<Long> findDoctorIdById(@Param("id") Long prescriptionId);

    @Query("select p from Prescription p where p.consultation.consultationId in :ids order by p.prescribedAt")
    List<Prescription> findByConsultationIds(@Param("ids") Collection<Long> consultationIds);
}
