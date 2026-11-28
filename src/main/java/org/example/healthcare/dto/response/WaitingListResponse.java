package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import org.example.healthcare.entity.WaitingListEntry;
import org.example.healthcare.entity.WaitingListEntry.WaitingListStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WaitingListResponse(Long entryId, Long patientId, String patientName, Long doctorId, String doctorName,
                                  LocalDate preferredDate, WaitingListStatus status, String notes,
                                  @Schema(description = "The slot offered to this patient (status OFFERED)")
                                  LocalDateTime offeredStartTime,
                                  @Schema(description = "Accept before this time, or the slot goes to the next patient")
                                  LocalDateTime offerExpiresAt,
                                  Long appointmentId, LocalDateTime createdAt,
                                  @Schema(description = "Explains the outcome when an offer could not be booked")
                                  String message) {
    public static WaitingListResponse from(WaitingListEntry e, String message) {
        return new WaitingListResponse(e.getEntryId(), e.getPatient().getPatientId(), e.getPatient().getPatientName(),
                e.getDoctor().getDoctorId(), e.getDoctor().getFullName(), e.getPreferredDate(), e.getStatus(),
                e.getNotes(), e.getOfferedStartTime(), e.getOfferExpiresAt(),
                e.getAppointment() == null ? null : e.getAppointment().getAppointmentId(), e.getCreatedAt(), message);
    }
}
