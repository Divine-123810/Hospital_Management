package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Activate (true) or deactivate (false) an account")
public class UserStatusRequest {

    @Schema(example = "false")
    @NotNull(message = "enabled is required (true or false)")
    private Boolean enabled;
}
