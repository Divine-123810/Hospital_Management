package org.example.healthcare.service;

import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ReportServiceTest {

    @Test
    void noShowRate_countsOnlyAppointmentsWhoseTimeCame() {
        Map<AppointmentStatus, Long> counts = new EnumMap<>(AppointmentStatus.class);
        for (AppointmentStatus s : AppointmentStatus.values()) {
            counts.put(s, 0L);
        }
        counts.put(AppointmentStatus.COMPLETED, 7L);
        counts.put(AppointmentStatus.NO_SHOW, 1L);
        counts.put(AppointmentStatus.APPROVED, 50L);
        assertThat(ReportService.noShowRate(counts)).isEqualTo(12.5);
    }

    @Test
    void percent_isZeroWhenThereIsNothingToCount() {
        assertThat(ReportService.percent(0, 0)).isZero();
        assertThat(ReportService.percent(1, 3)).isEqualTo(33.3);
    }
}
