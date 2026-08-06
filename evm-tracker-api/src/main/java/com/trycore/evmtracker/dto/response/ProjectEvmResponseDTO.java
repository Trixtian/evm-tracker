package com.trycore.evmtracker.dto.response;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Project data with per-activity and consolidated Earned Value indicators")
public class ProjectEvmResponseDTO {

    private Long id;

    private String name;

    private String description;

    private LocalDateTime createdAt;

    @Builder.Default
    private List<ActivityEvmResponseDTO> activities = new ArrayList<>();

    @Schema(description = "Indicators recomputed from the summed BAC, AC, PV and EV of every activity")
    private EvmMetricsDTO consolidatedMetrics;
}
