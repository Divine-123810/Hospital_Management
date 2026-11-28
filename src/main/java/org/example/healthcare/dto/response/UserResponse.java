package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.AppUser.AuthProvider;
import org.example.healthcare.entity.AppUser.Role;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "A user account as an admin sees it (never includes the password)")
public class UserResponse {

    private Long userId;
    private String fullName;
    private String email;
    private String phone;
    private Role role;
    private boolean enabled;
    private AuthProvider authProvider;
    @Schema(description = "true when the account can also log in with Google")
    private boolean googleLinked;
    private Long departmentId;
    private String departmentName;
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;
    @Schema(description = "Set while the account is locked after too many failed logins")
    private LocalDateTime lockedUntil;
    private int failedLoginAttempts;
}
