package com.trycore.evmtracker.dto.response;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.trycore.evmtracker.domain.ProjectAccessLevel;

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

    private String ownerUsername;

    private String createdBy;

    private LocalDateTime createdAt;

    @Schema(description = "What the caller may do here: ADMINISTRATOR and OWNER control everything, "
            + "COLLABORATOR reads the project header and only the activities assigned to them")
    private ProjectAccessLevel accessLevel;

    @Schema(description = "Whether the caller may rename or delete this project. Derived from "
            + "accessLevel server-side so the rule is not restated in the client",
            example = "true")
    private boolean canManageProject;

    @Schema(description = "Only the activities the caller is allowed to see")
    @Builder.Default
    private List<ActivityEvmResponseDTO> activities = new ArrayList<>();

    @Schema(description = "Indicators recomputed from the summed BAC, AC, PV and EV of the "
            + "activities present in this response, so they always describe what is on screen")
    private EvmMetricsDTO consolidatedMetrics;
}
