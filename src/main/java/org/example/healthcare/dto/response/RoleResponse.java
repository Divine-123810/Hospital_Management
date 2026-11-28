package org.example.healthcare.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.healthcare.entity.AppUser.Role;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "A role and what it is for")
public class RoleResponse {

    private Role role;
    private String description;
    @Schema(description = "true when an admin can give this role with PATCH /api/users/{id}/role")
    private boolean assignable;
}
