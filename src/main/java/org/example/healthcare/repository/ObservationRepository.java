package org.example.healthcare.repository;

import org.example.healthcare.entity.Observation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ObservationRepository extends JpaRepository<Observation, Long>, JpaSpecificationExecutor<Observation> {

    @Query("select o.patient.patientId from Observation o where o.observationId = :id")
    Optional<Long> findPatientIdById(@Param("id") Long observationId);

    @Query("select o from Observation o join fetch o.patient join fetch o.recordedBy where o.observationId = :id")
    Optional<Observation> findWithDetailsById(@Param("id") Long id);

    @Override
    @EntityGraph(attributePaths = {"patient", "recordedBy", "supersedes"})
    Page<Observation> findAll(Specification<Observation> spec, Pageable pageable);
}
