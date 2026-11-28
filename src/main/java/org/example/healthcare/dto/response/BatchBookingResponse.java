package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Outcome of a batch booking: which appointments were saved and which were refused")
public class BatchBookingResponse {

    private int requested;
    private int booked;
    private int failed;
    private List<Item> results;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(name = "BatchBookingItem")
    public static class Item {

        @Schema(description = "Position in the request, starting at 0", example = "0")
        private int index;

        @Schema(description = "true when the appointment was saved")
        private boolean booked;

        @Schema(description = "The saved appointment (only when booked)")
        private AppointmentResponse appointment;

        @Schema(description = "Why it was refused (only when not booked)", example = "The doctor is already booked around 2026-12-01T10:00")
        private String error;
    }
}
