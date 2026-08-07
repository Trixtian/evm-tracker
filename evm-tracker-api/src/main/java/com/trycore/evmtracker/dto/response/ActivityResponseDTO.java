package com.trycore.evmtracker.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Activity data as stored, without derived EVM indicators")
public class ActivityResponseDTO {

    private Long id;

    private String name;

    private Long projectId;

    @Schema(description = "BAC: total planned budget for the activity")
    private BigDecimal budgetAtCompletion;

    private BigDecimal plannedProgressPercentage;

    private BigDecimal actualProgressPercentage;

    @Schema(description = "AC: cost incurred to date")
    private BigDecimal actualCost;

    private Long assignedUserId;

    private String assignedUsername;

    private String createdBy;

    private LocalDateTime createdAt;

    private String lastModifiedBy;

    private LocalDateTime lastModifiedAt;
}
