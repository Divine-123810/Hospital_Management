package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.Valid;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "The doctor's complete weekly schedule; replaces the previous one")
public class AvailabilityRequest {

    @NotNull(message = "Slots are required (an empty list clears the schedule)")
    @Size(max = 50, message = "At most 50 slots")
    private List<@NotNull(message = "A slot cannot be null") @Valid AvailabilitySlotRequest> slots;
}
