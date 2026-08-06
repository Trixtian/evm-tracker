package com.trycore.evmtracker.dto.request;

import com.trycore.evmtracker.common.DomainConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Payload to create or update a project")
public class ProjectRequestDTO {

    @NotBlank(message = "Project name is required")
    @Size(max = DomainConstants.PROJECT_NAME_MAX_LENGTH,
            message = "Project name must not exceed {max} characters")
    @Schema(example = "Core Banking Migration")
    private String name;

    @Size(max = DomainConstants.PROJECT_DESCRIPTION_MAX_LENGTH,
            message = "Project description must not exceed {max} characters")
    @Schema(example = "Migration of the legacy core banking platform to a cloud-native stack")
    private String description;
}
