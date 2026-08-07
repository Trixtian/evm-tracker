package com.trycore.evmtracker.dto.request;

import com.trycore.evmtracker.common.SecurityConstants;
import com.trycore.evmtracker.domain.RoleName;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload to register a new user")
public class CreateUserRequestDTO {

    private static final String USERNAME_PATTERN = "^[a-zA-Z0-9._-]+$";

    @NotBlank(message = "Username is required")
    @Size(max = SecurityConstants.USERNAME_MAX_LENGTH,
            message = "Username must not exceed {max} characters")
    @Pattern(regexp = USERNAME_PATTERN,
            message = "Username may only contain letters, digits, dots, dashes and underscores")
    @Schema(example = "laura.gomez")
    private String username;

    @NotBlank(message = "Password is required")
    @Size(min = SecurityConstants.PASSWORD_MIN_LENGTH, max = SecurityConstants.PASSWORD_MAX_LENGTH,
            message = "Password must be between {min} and {max} characters")
    @Schema(description = "Stored only as a BCrypt hash", example = "Str0ngPassw0rd")
    private String password;

    @Size(max = SecurityConstants.FULL_NAME_MAX_LENGTH,
            message = "Full name must not exceed {max} characters")
    @Schema(example = "Laura Gómez")
    private String fullName;

    @NotNull(message = "Role is required")
    @Schema(example = "GESTOR")
    private RoleName role;
}
