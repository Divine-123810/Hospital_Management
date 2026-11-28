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
@ToString(exclude = {"currentPassword", "newPassword"})
@Schema(description = "Change (or, for Google-only accounts, set) the password of the logged-in account")
public class ChangePasswordRequest {

    @Schema(description = "Required unless the account has no password yet (created with Google)")
    private String currentPassword;

    @NotBlank(message = "New password is required")
    @Pattern(regexp = PasswordRules.PATTERN, message = PasswordRules.MESSAGE)
    private String newPassword;
}
