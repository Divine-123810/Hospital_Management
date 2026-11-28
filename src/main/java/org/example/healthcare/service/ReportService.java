package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.response.ReportResponses.*;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.entity.Doctor;
import org.example.healthcare.exception.GlobalExceptionHandler.BadRequestException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.repository.AppointmentRepository;
import org.example.healthcare.repository.ConsultationRepository;
import org.example.healthcare.repository.DiagnosisRepository;
import org.example.healthcare.repository.DoctorRepository;
import org.example.healthcare.repository.PatientRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final int MAX_DAYS = 366;

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final ConsultationRepository consultationRepository;
    private final DiagnosisRepository diagnosisRepository;
    private final Clock clock;

    public DashboardSummary summary(LocalDate from, LocalDate to) {
        Period p = period(from, to);
        Map<AppointmentStatus, Long> byStatus = countByStatus(appointmentRepository.findStartAndStatus(p.start(), p.end()));
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        return new DashboardSummary(p.from(), p.to(),
                patientRepository.count(),
                patientRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(p.start(), p.end()),
                doctorRepository.countByActiveTrue(),
                total, byStatus,
                noShowRate(byStatus),
                percent(byStatus.get(AppointmentStatus.CANCELLED) + byStatus.get(AppointmentStatus.REJECTED), total),
                consultationRepository.countByConsultationDateGreaterThanEqualAndConsultationDateLessThan(p.start(), p.end()));
    }

    public List<DailyAppointments> appointmentsPerDay(LocalDate from, LocalDate to) {
        Period p = period(from, to);
        Map<LocalDate, Map<AppointmentStatus, Long>> perDay = new TreeMap<>();
        for (LocalDate day = p.from(); !day.isAfter(p.to()); day = day.plusDays(1)) {
            perDay.put(day, emptyCounts());
        }
        for (Object[] row : appointmentRepository.findStartAndStatus(p.start(), p.end())) {
            LocalDate day = ((LocalDateTime) row[0]).toLocalDate();
            perDay.computeIfAbsent(day, d -> emptyCounts()).merge((AppointmentStatus) row[1], 1L, Long::sum);
        }
        List<DailyAppointments> result = new ArrayList<>();
        perDay.forEach((day, c) -> result.add(new DailyAppointments(day,
                c.values().stream().mapToLong(Long::longValue).sum(),
                c.get(AppointmentStatus.REQUESTED) + c.get(AppointmentStatus.APPROVED),
                c.get(AppointmentStatus.COMPLETED), c.get(AppointmentStatus.CANCELLED),
                c.get(AppointmentStatus.REJECTED), c.get(AppointmentStatus.NO_SHOW))));
        return result;
    }

    public List<DepartmentReport> departments(LocalDate from, LocalDate to) {
        Period p = period(from, to);
        Map<String, Map<AppointmentStatus, Long>> perDepartment = new HashMap<>();
        for (Object[] row : appointmentRepository.findDepartmentAndStatus(p.start(), p.end())) {
            String department = row[0] == null ? "Unassigned" : (String) row[0];
            perDepartment.computeIfAbsent(department, d -> emptyCounts()).merge((AppointmentStatus) row[1], 1L, Long::sum);
        }
        return perDepartment.entrySet().stream()
                .map(e -> new DepartmentReport(e.getKey(),
                        e.getValue().values().stream().mapToLong(Long::longValue).sum(),
                        e.getValue().get(AppointmentStatus.COMPLETED),
                        e.getValue().get(AppointmentStatus.NO_SHOW),
                        noShowRate(e.getValue())))
                .sorted(Comparator.comparingLong(DepartmentReport::appointments).reversed()
                        .thenComparing(DepartmentReport::department))
                .toList();
    }

    public DoctorReport doctor(Long doctorId, LocalDate from, LocalDate to) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor", doctorId));
        Period p = period(from, to);
        Map<AppointmentStatus, Long> byStatus =
                countByStatus(appointmentRepository.findStartAndStatusForDoctor(doctorId, p.start(), p.end()));
        List<DiagnosisCount> top = diagnosisRepository.topDiagnosesForDoctor(doctorId, p.start(), p.end(), PageRequest.of(0, 5))
                .stream()
                .map(row -> new DiagnosisCount((String) row[0], (String) row[1], ((Number) row[2]).longValue()))
                .toList();
        return new DoctorReport(doctorId, doctor.getFullName(), p.from(), p.to(),
                byStatus.values().stream().mapToLong(Long::longValue).sum(), byStatus, noShowRate(byStatus),
                appointmentRepository.countDistinctPatientsForDoctor(doctorId, p.start(), p.end()),
                consultationRepository.countByDoctorDoctorIdAndConsultationDateGreaterThanEqualAndConsultationDateLessThan(
                        doctorId, p.start(), p.end()),
                top);
    }

    private record Period(LocalDate from, LocalDate to, LocalDateTime start, LocalDateTime end) {
    }

    private Period period(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(29);
        if (start.isAfter(end)) {
            throw new BadRequestException("'from' must not be after 'to'");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_DAYS) {
            throw new BadRequestException("A report covers at most " + MAX_DAYS + " days");
        }
        return new Period(start, end, start.atStartOfDay(), end.plusDays(1).atStartOfDay());
    }

    private static Map<AppointmentStatus, Long> countByStatus(List<Object[]> rows) {
        Map<AppointmentStatus, Long> counts = emptyCounts();
        rows.forEach(row -> counts.merge((AppointmentStatus) row[1], 1L, Long::sum));
        return counts;
    }

    private static Map<AppointmentStatus, Long> emptyCounts() {
        Map<AppointmentStatus, Long> counts = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus status : AppointmentStatus.values()) {
            counts.put(status, 0L);
        }
        return counts;
    }

    static double noShowRate(Map<AppointmentStatus, Long> counts) {
        long noShow = counts.get(AppointmentStatus.NO_SHOW);
        return percent(noShow, counts.get(AppointmentStatus.COMPLETED) + noShow);
    }

    static double percent(long part, long whole) {
        return whole == 0 ? 0.0 : Math.round(part * 1000.0 / whole) / 10.0;
    }
}
