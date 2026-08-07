package com.trycore.evmtracker.dto.response;

import java.time.LocalDateTime;

import com.trycore.evmtracker.domain.AuditAction;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "One traceability entry: who did what, to which record and when")
public class AuditLogResponseDTO {

    private Long id;

    private String username;

    private AuditAction action;

    private String entityType;

    private Long entityId;

    private String detail;

    private LocalDateTime occurredAt;
}
