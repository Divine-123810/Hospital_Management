package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PasswordResetRequestResponse(
        String message,
        @Schema(description = "DEVELOPMENT ONLY (app.password-reset.expose-token=true): the token that would be emailed")
        String resetToken,
        long expiresInMinutes) {
}
