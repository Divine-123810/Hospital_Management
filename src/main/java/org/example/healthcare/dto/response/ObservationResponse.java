package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.Observation.ObservationType;
import org.example.healthcare.entity.AppUser.Role;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ObservationResponse {

    private Long observationId;
    private Long patientId;
    private ObservationType type;
    private String value;
    private String unit;
    private String notes;
    private LocalDateTime recordedAt;
    private Long recordedById;
    private String recordedByName;
    private Role recordedByRole;
    @Schema(description = "true when a later correction replaced this value")
    private boolean superseded;
    @Schema(description = "The observation this one corrects")
    private Long supersedesId;
}
