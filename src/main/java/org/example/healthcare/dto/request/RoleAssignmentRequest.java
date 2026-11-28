package org.example.healthcare.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.AppUser.Role;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "New role for a staff account: ADMIN, NURSE or RECEPTIONIST")
public class RoleAssignmentRequest {

    @Schema(example = "RECEPTIONIST")
    @NotNull(message = "Role is required")
    private Role role;

    @Schema(description = "Required when the new role is NURSE and the user has no department yet", example = "1")
    @Positive(message = "Department id must be positive")
    private Long departmentId;
}
