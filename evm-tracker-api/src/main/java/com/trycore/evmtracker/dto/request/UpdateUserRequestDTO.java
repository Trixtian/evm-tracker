package com.trycore.evmtracker.dto.request;

import com.trycore.evmtracker.common.SecurityConstants;
import com.trycore.evmtracker.domain.RoleName;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Editable part of an account. The username is deliberately absent: it identifies the user in
 * every audit entry ever written, so renaming it would silently break the trail.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Fields of a user account that an administrator may change")
public class UpdateUserRequestDTO {

    @Size(max = SecurityConstants.FULL_NAME_MAX_LENGTH,
            message = "Full name must not exceed {max} characters")
    @Schema(example = "Laura Gómez")
    private String fullName;

    @NotNull(message = "Role is required")
    @Schema(example = "GESTOR")
    private RoleName role;

    /** Null or blank leaves the current password untouched, which is the common case. */
    @Size(min = SecurityConstants.PASSWORD_MIN_LENGTH, max = SecurityConstants.PASSWORD_MAX_LENGTH,
            message = "Password must be between {min} and {max} characters")
    @Schema(description = "Optional. Provide only to reset the password; stored as a BCrypt hash",
            example = "Str0ngPassw0rd")
    private String password;
}
