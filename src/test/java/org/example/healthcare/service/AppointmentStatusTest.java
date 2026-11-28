package org.example.healthcare.service;

import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.example.healthcare.entity.Appointment.AppointmentStatus.*;

class AppointmentStatusTest {

    @Test
    void allowedMoves() {
        assertThat(REQUESTED.canTransitionTo(APPROVED)).isTrue();
        assertThat(REQUESTED.canTransitionTo(REJECTED)).isTrue();
        assertThat(REQUESTED.canTransitionTo(CANCELLED)).isTrue();
        assertThat(APPROVED.canTransitionTo(COMPLETED)).isTrue();
        assertThat(APPROVED.canTransitionTo(NO_SHOW)).isTrue();
        assertThat(APPROVED.canTransitionTo(CANCELLED)).isTrue();
    }

    @Test
    void forbiddenMoves() {
        assertThat(REQUESTED.canTransitionTo(COMPLETED)).isFalse();
        assertThat(APPROVED.canTransitionTo(REJECTED)).isFalse();
        for (AppointmentStatus finalStatus : new AppointmentStatus[]{REJECTED, CANCELLED, COMPLETED, NO_SHOW}) {
            for (AppointmentStatus next : AppointmentStatus.values()) {
                assertThat(finalStatus.canTransitionTo(next)).isFalse();
            }
        }
    }

    @Test
    void onlyRequestedAndApproved_blockTheSlot() {
        assertThat(AppointmentStatus.ACTIVE).containsExactlyInAnyOrder(REQUESTED, APPROVED);
    }
}
