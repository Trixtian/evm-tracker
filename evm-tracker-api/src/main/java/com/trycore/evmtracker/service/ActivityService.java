package com.trycore.evmtracker.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.domain.AuditAction;
import com.trycore.evmtracker.dto.request.ActivityRequestDTO;
import com.trycore.evmtracker.dto.response.ActivityEvmResponseDTO;
import com.trycore.evmtracker.dto.response.ActivityResponseDTO;
import com.trycore.evmtracker.entity.Activity;
import com.trycore.evmtracker.entity.Project;
import com.trycore.evmtracker.entity.User;
import com.trycore.evmtracker.exception.ForbiddenOperationException;
import com.trycore.evmtracker.mapper.ActivityMapper;
import com.trycore.evmtracker.repository.ActivityRepository;
import com.trycore.evmtracker.repository.UserRepository;
import com.trycore.evmtracker.security.AuthenticatedUserProvider;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

/**
 * Activity use cases. Access is always resolved through ProjectService, so the visibility
 * rule lives in one place and cannot be bypassed from this side.
 *
 * A collaborator (assigned to work in a project they do not own) may list, read, edit and
 * create activities, but only ever sees and touches the ones assigned to them, and may not
 * delete: removing work changes the indicators of a project that is not theirs.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ActivityService {

    private static final String AUDITED_ENTITY_TYPE = "Activity";
    private static final String ACTIVITY_NOT_FOUND_TEMPLATE = "Activity %d was not found in project %d";
    private static final String ASSIGNEE_NOT_FOUND_TEMPLATE = "Assigned user %d was not found";
    private static final String NOT_ASSIGNED_MESSAGE =
            "You can only work on the activities assigned to you in this project";
    private static final String CANNOT_DELETE_MESSAGE =
            "Only the owner of the project or an administrator can delete an activity";
    private static final String CREATED_DETAIL_TEMPLATE = "Creó la actividad '%s' en el proyecto %d";
    private static final String UPDATED_DETAIL_TEMPLATE = "Actualizó la actividad '%s' en el proyecto %d";
    private static final String DELETED_DETAIL_TEMPLATE = "Eliminó la actividad '%s' del proyecto %d";

    private final ActivityRepository activityRepository;
    private final UserRepository userRepository;
    private final ActivityMapper activityMapper;
    private final EvmCalculationService evmCalculationService;
    private final ProjectService projectService;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final AuditLogService auditLogService;

    @Transactional
    public ActivityResponseDTO create(Long projectId, ActivityRequestDTO request) {
        ProjectAccess access = projectService.requireAccess(projectId);

        Activity activity = activityMapper.toEntity(request);
        activity.setProject(access.project());
        activity.setAssignedTo(resolveAssigneeForCreation(request, access));

        Activity savedActivity = activityRepository.save(activity);
        auditLogService.record(AuditAction.CREATE, AUDITED_ENTITY_TYPE, savedActivity.getId(),
                CREATED_DETAIL_TEMPLATE.formatted(savedActivity.getName(), projectId));
        return activityMapper.toResponse(savedActivity);
    }

    public List<ActivityEvmResponseDTO> findAllByProject(Long projectId) {
        ProjectAccess access = projectService.requireAccess(projectId);

        List<Activity> visibleActivities = access.allowsEveryActivity()
                ? activityRepository.findByProjectId(projectId)
                : activityRepository.findByProjectIdAndAssignedToId(projectId, currentUserId());

        return visibleActivities.stream().map(evmCalculationService::calculateActivityEvm).toList();
    }

    public ActivityEvmResponseDTO findById(Long projectId, Long activityId) {
        return evmCalculationService.calculateActivityEvm(requireReachableActivity(projectId, activityId));
    }

    @Transactional
    public ActivityResponseDTO update(Long projectId, Long activityId, ActivityRequestDTO request) {
        Activity activity = requireReachableActivity(projectId, activityId);
        activityMapper.applyRequest(activity, request);
        // Reassigning is allowed; a collaborator handing over their last activity in a project
        // they do not own loses access to it on the next request, which is the intended effect.
        activity.setAssignedTo(resolveAssignee(request.getAssignedUserId()));

        // Flushing here forces the @LastModifiedBy and @LastModifiedDate callbacks to run before
        // the entity is mapped, so the response carries the audit fields instead of nulls.
        Activity updatedActivity = activityRepository.saveAndFlush(activity);

        auditLogService.record(AuditAction.UPDATE, AUDITED_ENTITY_TYPE, updatedActivity.getId(),
                UPDATED_DETAIL_TEMPLATE.formatted(updatedActivity.getName(), projectId));
        return activityMapper.toResponse(updatedActivity);
    }

    @Transactional
    public void delete(Long projectId, Long activityId) {
        ProjectAccess access = projectService.requireAccess(projectId);
        if (!access.allowsProjectManagement()) {
            throw new ForbiddenOperationException(CANNOT_DELETE_MESSAGE);
        }

        Activity activity = requireActivityOfProject(projectId, activityId);
        String activityName = activity.getName();

        /*
         * The access check loaded the parent project with its activities collection, so that
         * collection is managed in this same persistence context and still holds this row.
         * Calling activityRepository.delete() on its own is undone at flush time, because
         * Project cascades ALL over the collection and re-saves what it still references.
         * Removing it through the parent lets orphanRemoval issue the DELETE.
         */
        Project owningProject = activity.getProject();
        owningProject.removeActivity(activity);

        // Flushing surfaces the DELETE here instead of at commit, so a failure is attributed
        // to this method and the audit entry is only written once the row is really gone.
        activityRepository.flush();

        auditLogService.record(AuditAction.DELETE, AUDITED_ENTITY_TYPE, activityId,
                DELETED_DETAIL_TEMPLATE.formatted(activityName, projectId));
    }

    /** Resolves the activity and refuses it when a collaborator reaches for somebody else's work. */
    private Activity requireReachableActivity(Long projectId, Long activityId) {
        ProjectAccess access = projectService.requireAccess(projectId);
        Activity activity = requireActivityOfProject(projectId, activityId);

        if (!access.allowsEveryActivity() && !isAssignedToCurrentUser(activity)) {
            throw new ForbiddenOperationException(NOT_ASSIGNED_MESSAGE);
        }
        return activity;
    }

    private Activity requireActivityOfProject(Long projectId, Long activityId) {
        return activityRepository.findByIdAndProjectId(activityId, projectId)
                .orElseThrow(() -> new EntityNotFoundException(
                        ACTIVITY_NOT_FOUND_TEMPLATE.formatted(activityId, projectId)));
    }

    private boolean isAssignedToCurrentUser(Activity activity) {
        return activity.getAssignedTo() != null
                && currentUserId().equals(activity.getAssignedTo().getId());
    }

    /**
     * An unassigned activity is invisible to a collaborator, so when one creates work without
     * naming an assignee it is given to them; an owner may still leave it unassigned.
     */
    private User resolveAssigneeForCreation(ActivityRequestDTO request, ProjectAccess access) {
        if (request.getAssignedUserId() == null && !access.allowsEveryActivity()) {
            return authenticatedUserProvider.requireCurrentUser();
        }
        return resolveAssignee(request.getAssignedUserId());
    }

    /** A null assignee is valid and clears any previous assignment. */
    private User resolveAssignee(Long assignedUserId) {
        if (assignedUserId == null) {
            return null;
        }
        return userRepository.findById(assignedUserId)
                .orElseThrow(() -> new EntityNotFoundException(
                        ASSIGNEE_NOT_FOUND_TEMPLATE.formatted(assignedUserId)));
    }

    private Long currentUserId() {
        return authenticatedUserProvider.requireCurrentUser().getId();
    }
}
