package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Ask for a password reset link")
public class PasswordResetRequest {

    @Schema(example = "john.doe@mail.com")
    @NotBlank(message = "Email is required")
    @Email(message = "Email must be a valid address")
    private String email;
}
