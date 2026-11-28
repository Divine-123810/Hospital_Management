package org.example.healthcare.repository;

import jakarta.persistence.LockModeType;
import org.example.healthcare.entity.Doctor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long>, JpaSpecificationExecutor<Doctor> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByLicenseNumberIgnoreCase(String licenseNumber);

    long countByActiveTrue();

    @Query("select d.doctorId from Doctor d where d.user.userId = :userId")
    Optional<Long> findIdByUserId(@Param("userId") Long userId);

    @Query("select d from Doctor d join fetch d.user left join fetch d.department where d.doctorId = :id")
    Optional<Doctor> findWithDetailsById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.doctorId = :id")
    Optional<Doctor> findByIdForUpdate(@Param("id") Long id);

    @Override
    @EntityGraph(attributePaths = "department")
    Page<Doctor> findAll(Specification<Doctor> spec, Pageable pageable);
}
