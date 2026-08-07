package com.trycore.evmtracker.controller;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.trycore.evmtracker.common.SecurityConstants;
import com.trycore.evmtracker.dto.response.ApiErrorResponseDTO;
import com.trycore.evmtracker.dto.response.AuditLogResponseDTO;
import com.trycore.evmtracker.service.AuditLogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(value = AuditLogController.AUDIT_LOGS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@PreAuthorize(SecurityConstants.HAS_ROLE_ADMIN)
@Tag(name = "Audit log", description = "Traceability of who did what. ADMIN only")
public class AuditLogController {

    static final String AUDIT_LOGS_PATH = "/api/v1/admin/audit-logs";

    private static final String SIZE_DESCRIPTION = "How many entries to return, capped server-side at 500";
    private static final String SIZE_EXAMPLE = "100";

    private final AuditLogService auditLogService;

    @GetMapping
    @Operation(summary = "Read the most recent traceability entries",
            description = "Returns logins and every create, update and delete performed on projects, "
                    + "activities and users, newest first.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Entries returned, newest first",
                    content = @Content(array = @ArraySchema(
                            schema = @Schema(implementation = AuditLogResponseDTO.class)))),
            @ApiResponse(responseCode = "400", description = "The size parameter is not a number",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = "The caller is not an ADMIN",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public List<AuditLogResponseDTO> findRecent(
            @Parameter(description = SIZE_DESCRIPTION, example = SIZE_EXAMPLE)
            @RequestParam(required = false) Integer size) {
        return auditLogService.findRecent(size);
    }
}
