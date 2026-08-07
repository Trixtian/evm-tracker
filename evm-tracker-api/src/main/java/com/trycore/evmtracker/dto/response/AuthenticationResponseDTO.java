package com.trycore.evmtracker.dto.response;

import com.trycore.evmtracker.domain.RoleName;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Issued token plus the identity behind it")
public class AuthenticationResponseDTO {

    @Schema(description = "Signed JWT to send as: Authorization: Bearer <token>")
    private String token;

    @Schema(description = "Token lifetime in seconds", example = "28800")
    private long expiresInSeconds;

    private String username;

    private String fullName;

    private RoleName role;
}
