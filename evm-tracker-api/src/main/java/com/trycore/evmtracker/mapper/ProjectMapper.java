package com.trycore.evmtracker.mapper;

import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Component;

import com.trycore.evmtracker.dto.request.ProjectRequestDTO;
import com.trycore.evmtracker.dto.response.ActivityResponseDTO;
import com.trycore.evmtracker.dto.response.ProjectResponseDTO;
import com.trycore.evmtracker.entity.Project;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ProjectMapper {

    private final ActivityMapper activityMapper;

    /** The owner is attached by the service, which knows the authenticated user. */
    public Project toEntity(ProjectRequestDTO request) {
        Project project = new Project();
        applyRequest(project, request);
        return project;
    }

    /** Mutates the managed entity in place so JPA dirty checking issues the update. */
    public void applyRequest(Project project, ProjectRequestDTO request) {
        project.setName(request.getName());
        project.setDescription(request.getDescription());
    }

    public ProjectResponseDTO toResponse(Project project) {
        List<ActivityResponseDTO> activities = project.getActivities() == null
                ? Collections.emptyList()
                : project.getActivities().stream().map(activityMapper::toResponse).toList();

        return ProjectResponseDTO.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .ownerUsername(project.getOwner() == null ? null : project.getOwner().getUsername())
                .createdBy(project.getCreatedBy())
                .createdAt(project.getCreatedAt())
                .lastModifiedBy(project.getLastModifiedBy())
                .lastModifiedAt(project.getLastModifiedAt())
                .activities(activities)
                .build();
    }
}
