package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BatchBookingRequest {

    @NotEmpty(message = "At least one appointment is required")
    @Size(max = 50, message = "At most 50 appointments per batch")
    private List<@NotNull(message = "An appointment entry cannot be null") @Valid AppointmentRequest> appointments;
}
