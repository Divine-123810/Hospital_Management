package org.example.healthcare.repository;

import org.example.healthcare.entity.WaitingListEntry;
import org.example.healthcare.entity.WaitingListEntry.WaitingListStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WaitingListRepository extends JpaRepository<WaitingListEntry, Long>, JpaSpecificationExecutor<WaitingListEntry> {

    @Query("select w from WaitingListEntry w join fetch w.patient join fetch w.doctor where w.entryId = :id")
    Optional<WaitingListEntry> findWithDetailsById(@Param("id") Long id);

    boolean existsByPatientPatientIdAndDoctorDoctorIdAndStatusIn(Long patientId, Long doctorId,
                                                                 Collection<WaitingListStatus> statuses);

    boolean existsByEntryIdAndPatientPatientId(Long entryId, Long patientId);

    boolean existsByDoctorDoctorIdAndOfferedStartTimeAndStatus(Long doctorId, LocalDateTime offeredStartTime,
                                                              WaitingListStatus status);

    @Query("""
            select w from WaitingListEntry w join fetch w.patient
            where w.doctor.doctorId = :doctorId
              and w.status = :waiting
              and (w.preferredDate is null or w.preferredDate = :date)
              and w.entryId <> :excludeId
            order by w.createdAt asc, w.entryId asc
            """)
    List<WaitingListEntry> findCandidates(@Param("doctorId") Long doctorId, @Param("date") LocalDate date,
                                          @Param("excludeId") Long excludeId,
                                          @Param("waiting") WaitingListStatus waiting);

    @Query("select w from WaitingListEntry w join fetch w.doctor where w.status = :offered and w.offerExpiresAt < :now")
    List<WaitingListEntry> findExpiredOffers(@Param("now") LocalDateTime now, @Param("offered") WaitingListStatus offered);

    @Override
    @EntityGraph(attributePaths = {"patient", "doctor"})
    Page<WaitingListEntry> findAll(Specification<WaitingListEntry> spec, Pageable pageable);
}
