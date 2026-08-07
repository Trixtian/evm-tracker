package com.trycore.evmtracker.dto.request;

import com.trycore.evmtracker.domain.RoleName;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload to change the role of an existing user")
public class AssignRoleRequestDTO {

    @NotNull(message = "Role is required")
    @Schema(example = "ADMIN")
    private RoleName role;
}
