package org.example.healthcare.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import org.example.healthcare.entity.Appointment.AppointmentStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class ReportResponses {

    private ReportResponses() {
    }

    @Schema(name = "DashboardSummary")
    public record DashboardSummary(
            LocalDate from, LocalDate to,
            long totalPatients, long newPatients, long activeDoctors,
            long appointments, Map<AppointmentStatus, Long> appointmentsByStatus,
            @Schema(description = "NO_SHOW / (COMPLETED + NO_SHOW), in percent") double noShowRatePercent,
            @Schema(description = "CANCELLED + REJECTED / all, in percent") double cancellationRatePercent,
            long consultations) {
    }

    @Schema(name = "DailyAppointments")
    public record DailyAppointments(LocalDate date, long total, long open, long completed, long cancelled,
                                    long rejected, long noShow) {
    }

    @Schema(name = "DepartmentReport")
    public record DepartmentReport(String department, long appointments, long completed, long noShow,
                                   double noShowRatePercent) {
    }

    @Schema(name = "DiagnosisCount")
    public record DiagnosisCount(String code, String description, long count) {
    }

    @Schema(name = "DoctorReport")
    public record DoctorReport(Long doctorId, String doctorName, LocalDate from, LocalDate to,
                               long appointments, Map<AppointmentStatus, Long> appointmentsByStatus,
                               double noShowRatePercent, long distinctPatients, long consultations,
                               List<DiagnosisCount> topDiagnoses) {
    }
}
