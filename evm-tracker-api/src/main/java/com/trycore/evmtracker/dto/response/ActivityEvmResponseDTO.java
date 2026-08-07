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
@Schema(description = "Activity data enriched with its Earned Value indicators")
public class ActivityEvmResponseDTO {

    private Long id;

    private String name;

    private Long projectId;

    private BigDecimal budgetAtCompletion;

    private BigDecimal plannedProgressPercentage;

    private BigDecimal actualProgressPercentage;

    private BigDecimal actualCost;

    private Long assignedUserId;

    private String assignedUsername;

    private String createdBy;

    private LocalDateTime createdAt;

    private EvmMetricsDTO metrics;
}
