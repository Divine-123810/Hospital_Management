package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;
import java.time.LocalTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AvailabilitySlotResponse {

    private Long availabilityId;
    private DayOfWeek dayOfWeek;
    @Schema(type = "string", example = "08:00")
    private LocalTime startTime;
    @Schema(type = "string", example = "12:00")
    private LocalTime endTime;
}
