package org.example.healthcare.repository;

import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.entity.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long>, JpaSpecificationExecutor<Patient> {

    boolean existsByEmailIgnoreCase(String email);

    Optional<Patient> findFirstByEmailIgnoreCase(String email);

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(java.time.LocalDateTime from, java.time.LocalDateTime to);

    boolean existsByEmailIgnoreCaseAndPatientIdNot(String email, Long patientId);

    boolean existsByNationalId(String nationalId);

    boolean existsByNationalIdAndPatientIdNot(String nationalId, Long patientId);

    @Query("select p.patientId from Patient p where p.user.userId = :userId")
    Optional<Long> findIdByUserId(@Param("userId") Long userId);

    @Query("select p from Patient p left join fetch p.primaryDoctor where p.patientId = :id")
    Optional<Patient> findWithDoctorById(@Param("id") Long id);

    @Query("select p from Patient p left join fetch p.primaryDoctor where p.patientNumber = :number")
    Optional<Patient> findByPatientNumber(@Param("number") String patientNumber);

    @Query(value = "select nextval('patient_number_seq')", nativeQuery = true)
    long nextPatientNumber();

    @Query("""
            select case when count(p) > 0 then true else false end
            from Patient p left join p.primaryDoctor pd
            where p.patientId = :patientId
              and (pd.doctorId = :doctorId
                   or exists (select a.appointmentId from Appointment a
                              where a.patient = p and a.doctor.doctorId = :doctorId
                                and a.status not in :excluded))
            """)
    boolean isAssignedToDoctor(@Param("patientId") Long patientId, @Param("doctorId") Long doctorId,
                               @Param("excluded") Collection<AppointmentStatus> excluded);

    @Query("""
            select case when count(p) > 0 then true else false end
            from Patient p left join p.primaryDoctor pd left join pd.department pdd
            where p.patientId = :patientId
              and (pdd.departmentId = :departmentId
                   or exists (select a.appointmentId from Appointment a join a.doctor ad
                              where a.patient = p and ad.department.departmentId = :departmentId
                                and a.status not in :excluded))
            """)
    boolean isInDepartment(@Param("patientId") Long patientId, @Param("departmentId") Long departmentId,
                           @Param("excluded") Collection<AppointmentStatus> excluded);

    @Override
    @EntityGraph(attributePaths = "primaryDoctor")
    Page<Patient> findAll(Specification<Patient> spec, Pageable pageable);
}
