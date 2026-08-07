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
@Schema(description = "Project data with its activities, without derived EVM indicators")
public class ProjectResponseDTO {

    private Long id;

    private String name;

    private String description;

    @Schema(description = "Username of the owner; a GESTOR only sees projects they own")
    private String ownerUsername;

    private String createdBy;

    private LocalDateTime createdAt;

    private String lastModifiedBy;

    private LocalDateTime lastModifiedAt;

    @Builder.Default
    private List<ActivityResponseDTO> activities = new ArrayList<>();
}
