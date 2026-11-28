package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Builder;
import org.example.healthcare.entity.AppUser.Role;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Returned by sign-up, login and Google login. Put accessToken into Swagger's Authorize button.")
public class AuthResponse {

    @Schema(description = "The JWT. Send it as the header  Authorization: Bearer <accessToken>")
    private String accessToken;

    @Schema(example = "Bearer")
    private String tokenType;

    @Schema(description = "Seconds until the token expires", example = "3600")
    private Long expiresIn;

    @Schema(description = "Long-lived token for POST /api/auth/refresh. Each one works once; keep it secret.")
    private String refreshToken;

    @Schema(description = "Seconds until the refresh token expires", example = "1209600")
    private Long refreshExpiresIn;

    private Long userId;
    private String fullName;
    private String email;
    private Role role;

    @Schema(description = "Only for DOCTOR accounts")
    private Long doctorId;

    @Schema(description = "Only for PATIENT accounts")
    private Long patientId;

    @Schema(description = "Department of a NURSE or RECEPTIONIST")
    private Long departmentId;
}
