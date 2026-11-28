package org.example.healthcare.repository;

import org.example.healthcare.entity.Appointment;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>, JpaSpecificationExecutor<Appointment> {

    @Query("""
            select a from Appointment a
            join fetch a.patient
            join fetch a.doctor d
            left join fetch d.department
            where a.appointmentId = :id
            """)
    Optional<Appointment> findWithDetailsById(@Param("id") Long id);

    @Query("""
            select count(a) from Appointment a
            where a.doctor.doctorId = :doctorId
              and a.status in :statuses
              and a.startTime < :end and a.endTime > :start
              and a.appointmentId <> :excludeId
            """)
    long countDoctorOverlaps(@Param("doctorId") Long doctorId, @Param("statuses") Collection<AppointmentStatus> statuses,
                             @Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
                             @Param("excludeId") Long excludeId);

    @Query("""
            select count(a) from Appointment a
            where a.patient.patientId = :patientId
              and a.status in :statuses
              and a.startTime < :end and a.endTime > :start
              and a.appointmentId <> :excludeId
            """)
    long countPatientOverlaps(@Param("patientId") Long patientId, @Param("statuses") Collection<AppointmentStatus> statuses,
                              @Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
                              @Param("excludeId") Long excludeId);

    boolean existsByAppointmentIdAndDoctorDoctorId(Long appointmentId, Long doctorId);

    boolean existsByAppointmentIdAndPatientPatientId(Long appointmentId, Long patientId);

    boolean existsByDoctorDoctorIdAndStatusIn(Long doctorId, Collection<AppointmentStatus> statuses);

    @Query("""
            select a from Appointment a
            where a.status = :approved and a.endTime < :cutoff
              and not exists (select c.consultationId from Consultation c where c.appointment = a)
            """)
    List<Appointment> findMissed(@Param("cutoff") LocalDateTime cutoff, @Param("approved") AppointmentStatus approved);

    @Query("select a from Appointment a where a.status = :requested and a.startTime < :now")
    List<Appointment> findExpiredRequests(@Param("now") LocalDateTime now, @Param("requested") AppointmentStatus requested);

    @Query("""
            select a from Appointment a join fetch a.patient join fetch a.doctor d left join fetch d.department
            where a.status = :approved and a.startTime >= :from and a.startTime < :to
            order by a.startTime
            """)
    List<Appointment> findUpcoming(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                   @Param("approved") AppointmentStatus approved);

    @Query("select a.startTime, a.status from Appointment a where a.startTime >= :from and a.startTime < :to")
    List<Object[]> findStartAndStatus(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select a.startTime, a.status from Appointment a
            where a.doctor.doctorId = :doctorId and a.startTime >= :from and a.startTime < :to
            """)
    List<Object[]> findStartAndStatusForDoctor(@Param("doctorId") Long doctorId,
                                              @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select dep.name, a.status from Appointment a join a.doctor doc left join doc.department dep
            where a.startTime >= :from and a.startTime < :to
            """)
    List<Object[]> findDepartmentAndStatus(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select count(distinct a.patient.patientId) from Appointment a
            where a.doctor.doctorId = :doctorId and a.startTime >= :from and a.startTime < :to
            """)
    long countDistinctPatientsForDoctor(@Param("doctorId") Long doctorId,
                                        @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Override
    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.department"})
    Page<Appointment> findAll(Specification<Appointment> spec, Pageable pageable);
}
