package org.example.healthcare.service;

import org.example.healthcare.dto.request.AvailabilitySlotRequest;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DoctorServiceTest {

    private static AvailabilitySlotRequest slot(DayOfWeek day, int startHour, int startMinute, int endHour, int endMinute) {
        return new AvailabilitySlotRequest(day, LocalTime.of(startHour, startMinute), LocalTime.of(endHour, endMinute));
    }

    @Test
    void separateWindows_areAccepted() {
        assertThatCode(() -> DoctorService.validateSlots(List.of(
                slot(DayOfWeek.MONDAY, 8, 0, 12, 0),
                slot(DayOfWeek.MONDAY, 13, 0, 16, 30),
                slot(DayOfWeek.TUESDAY, 8, 0, 12, 0)))).doesNotThrowAnyException();
    }

    @Test
    void overlappingWindows_onTheSameDay_areRefused() {
        assertThatThrownBy(() -> DoctorService.validateSlots(List.of(
                slot(DayOfWeek.MONDAY, 8, 0, 12, 0),
                slot(DayOfWeek.MONDAY, 11, 0, 14, 0))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("overlap");
    }

    @Test
    void windowsMustBeOnTheHalfHour() {
        assertThatThrownBy(() -> DoctorService.validateSlots(List.of(slot(DayOfWeek.FRIDAY, 8, 15, 12, 0))))
                .isInstanceOf(BusinessRuleException.class);
    }
}
