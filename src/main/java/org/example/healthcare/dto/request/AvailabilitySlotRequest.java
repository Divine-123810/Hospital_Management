package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;
import java.time.LocalTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "One weekly working window. Times on the hour or half-hour.")
public class AvailabilitySlotRequest {

    @Schema(example = "MONDAY")
    @NotNull(message = "Day of week is required (MONDAY ... SUNDAY)")
    private DayOfWeek dayOfWeek;

    @Schema(type = "string", example = "08:00")
    @NotNull(message = "Start time is required")
    private LocalTime startTime;

    @Schema(type = "string", example = "12:00")
    @NotNull(message = "End time is required")
    private LocalTime endTime;

    @AssertTrue(message = "Start time must be before end time")
    @Schema(hidden = true)
    public boolean isTimeRangeValid() {
        return startTime == null || endTime == null || startTime.isBefore(endTime);
    }
}
