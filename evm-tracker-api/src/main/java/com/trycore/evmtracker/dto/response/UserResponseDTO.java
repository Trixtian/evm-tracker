package com.trycore.evmtracker.dto.response;

import java.time.LocalDateTime;

import com.trycore.evmtracker.domain.RoleName;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Public view of a user. The password hash is never part of this contract. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "User account without any credential material")
public class UserResponseDTO {

    private Long id;

    private String username;

    private String fullName;

    private RoleName role;

    private boolean enabled;

    private String createdBy;

    private LocalDateTime createdDate;
}
