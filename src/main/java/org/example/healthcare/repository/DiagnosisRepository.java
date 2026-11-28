package org.example.healthcare.repository;

import org.example.healthcare.entity.Diagnosis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DiagnosisRepository extends JpaRepository<Diagnosis, Long> {

    @Query("select d.consultation.doctor.doctorId from Diagnosis d where d.diagnosisId = :id")
    Optional<Long> findDoctorIdById(@Param("id") Long diagnosisId);

    @Query("""
            select d.code, d.description, count(d) from Diagnosis d
            where d.consultation.doctor.doctorId = :doctorId and d.diagnosedAt >= :from and d.diagnosedAt < :to
            group by d.code, d.description
            order by count(d) desc
            """)
    List<Object[]> topDiagnosesForDoctor(@Param("doctorId") Long doctorId, @Param("from") java.time.LocalDateTime from,
                                        @Param("to") java.time.LocalDateTime to,
                                        org.springframework.data.domain.Pageable limit);

    @Query("select d from Diagnosis d where d.consultation.consultationId in :ids order by d.diagnosedAt")
    List<Diagnosis> findByConsultationIds(@Param("ids") Collection<Long> consultationIds);
}
