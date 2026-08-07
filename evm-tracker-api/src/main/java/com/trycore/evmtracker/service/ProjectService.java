package com.trycore.evmtracker.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.domain.AuditAction;
import com.trycore.evmtracker.domain.ProjectAccessLevel;
import com.trycore.evmtracker.dto.request.ProjectRequestDTO;
import com.trycore.evmtracker.dto.response.ActivityEvmResponseDTO;
import com.trycore.evmtracker.dto.response.ProjectEvmResponseDTO;
import com.trycore.evmtracker.dto.response.ProjectResponseDTO;
import com.trycore.evmtracker.entity.Project;
import com.trycore.evmtracker.exception.ForbiddenOperationException;
import com.trycore.evmtracker.mapper.ProjectMapper;
import com.trycore.evmtracker.repository.ProjectRepository;
import com.trycore.evmtracker.security.AuthenticatedUserProvider;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

/**
 * Project use cases. Every read is scoped to what the current user may see, and the
 * indicators returned always describe exactly the activities included in the response.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private static final String AUDITED_ENTITY_TYPE = "Project";
    private static final String PROJECT_NOT_FOUND_TEMPLATE = "Project %d was not found";
    private static final String NOT_PROJECT_MANAGER_MESSAGE =
            "Only the owner of the project or an administrator can modify or delete it";
    private static final String CREATED_DETAIL_TEMPLATE = "Creó el proyecto '%s'";
    private static final String UPDATED_DETAIL_TEMPLATE = "Actualizó el proyecto '%s'";
    private static final String DELETED_DETAIL_TEMPLATE = "Eliminó el proyecto '%s' y %d actividad(es)";

    private final ProjectRepository projectRepository;
    private final ProjectMapper projectMapper;
    private final EvmCalculationService evmCalculationService;
    private final ProjectAccessPolicy projectAccessPolicy;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final AuditLogService auditLogService;

    @Transactional
    public ProjectResponseDTO create(ProjectRequestDTO request) {
        Project project = projectMapper.toEntity(request);
        // The creator becomes the owner, which is what grants full control later on.
        project.setOwner(authenticatedUserProvider.requireCurrentUser());

        Project savedProject = projectRepository.save(project);
        auditLogService.record(AuditAction.CREATE, AUDITED_ENTITY_TYPE, savedProject.getId(),
                CREATED_DETAIL_TEMPLATE.formatted(savedProject.getName()));
        return projectMapper.toResponse(savedProject);
    }

    public List<ProjectEvmResponseDTO> findAll() {
        if (authenticatedUserProvider.isCurrentUserAdmin()) {
            return projectRepository.findAllBy().stream()
                    .map(project -> toVisibleResponse(project, ProjectAccessLevel.ADMINISTRATOR))
                    .toList();
        }

        Long currentUserId = authenticatedUserProvider.requireCurrentUser().getId();
        return projectRepository.findAllVisibleTo(currentUserId).stream()
                .map(project -> toVisibleResponse(project, levelOf(project, currentUserId)))
                .toList();
    }

    public ProjectEvmResponseDTO findById(Long projectId) {
        ProjectAccess access = requireAccess(projectId);
        return toVisibleResponse(access.project(), access.level());
    }

    @Transactional
    public ProjectResponseDTO update(Long projectId, ProjectRequestDTO request) {
        Project project = requireManageableProject(projectId);
        projectMapper.applyRequest(project, request);

        // Flushing here forces the @LastModifiedBy and @LastModifiedDate callbacks to run before
        // the entity is mapped, so the response carries the audit fields instead of nulls.
        Project updatedProject = projectRepository.saveAndFlush(project);

        auditLogService.record(AuditAction.UPDATE, AUDITED_ENTITY_TYPE, updatedProject.getId(),
                UPDATED_DETAIL_TEMPLATE.formatted(updatedProject.getName()));
        return projectMapper.toResponse(updatedProject);
    }

    /** Cascading and orphan removal delete the project activities along with it. */
    @Transactional
    public void delete(Long projectId) {
        Project project = requireManageableProject(projectId);
        String detail = DELETED_DETAIL_TEMPLATE.formatted(project.getName(), project.getActivities().size());

        projectRepository.delete(project);
        auditLogService.record(AuditAction.DELETE, AUDITED_ENTITY_TYPE, projectId, detail);
    }

    /**
     * Resolves the project together with the power the caller has over it.
     *
     * Answers 404 rather than 403 when there is no access at all: a 403 would confirm that the
     * identifier exists and let a GESTOR enumerate other people's projects. Once access exists,
     * a narrower permission is reported as 403, because there is nothing left to hide.
     */
    public ProjectAccess requireAccess(Long projectId) {
        Project project = projectRepository.findWithActivitiesById(projectId)
                .orElseThrow(() -> projectNotFound(projectId));

        return projectAccessPolicy.resolveAccessLevel(project)
                .map(level -> new ProjectAccess(project, level))
                .orElseThrow(() -> projectNotFound(projectId));
    }

    /** For operations reserved to the owner and administrators. */
    public Project requireManageableProject(Long projectId) {
        ProjectAccess access = requireAccess(projectId);
        if (!access.allowsProjectManagement()) {
            throw new ForbiddenOperationException(NOT_PROJECT_MANAGER_MESSAGE);
        }
        return access.project();
    }

    /**
     * A collaborator receives the project header and only their own activities, so the
     * consolidated indicators are recomputed over that subset: showing the whole project's
     * CPI next to a partial activity table would be both confusing and a leak.
     */
    private ProjectEvmResponseDTO toVisibleResponse(Project project, ProjectAccessLevel level) {
        ProjectEvmResponseDTO response = evmCalculationService.calculateProjectEvm(project);
        response.setAccessLevel(level);
        response.setCanManageProject(level.allowsProjectManagement());

        if (level.allowsEveryActivity()) {
            return response;
        }

        Long currentUserId = authenticatedUserProvider.requireCurrentUser().getId();
        List<ActivityEvmResponseDTO> assignedActivities = response.getActivities().stream()
                .filter(activity -> currentUserId.equals(activity.getAssignedUserId()))
                .toList();

        response.setActivities(assignedActivities);
        response.setConsolidatedMetrics(evmCalculationService.consolidate(assignedActivities));
        return response;
    }

    /** The query already proved visibility, so no membership check is needed here. */
    private ProjectAccessLevel levelOf(Project project, Long currentUserId) {
        boolean owned = project.getOwner() != null && currentUserId.equals(project.getOwner().getId());
        return owned ? ProjectAccessLevel.OWNER : ProjectAccessLevel.COLLABORATOR;
    }

    private EntityNotFoundException projectNotFound(Long projectId) {
        return new EntityNotFoundException(PROJECT_NOT_FOUND_TEMPLATE.formatted(projectId));
    }
}
