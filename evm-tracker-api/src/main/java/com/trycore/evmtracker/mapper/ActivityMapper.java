package com.trycore.evmtracker.mapper;

import org.springframework.stereotype.Component;

import com.trycore.evmtracker.dto.request.ActivityRequestDTO;
import com.trycore.evmtracker.dto.response.ActivityResponseDTO;
import com.trycore.evmtracker.entity.Activity;
import com.trycore.evmtracker.entity.User;

@Component
public class ActivityMapper {

    /** The owning project and the assignee are attached by the service, which resolves them. */
    public Activity toEntity(ActivityRequestDTO request) {
        Activity activity = new Activity();
        applyRequest(activity, request);
        return activity;
    }

    /** Mutates the managed entity in place so JPA dirty checking issues the update. */
    public void applyRequest(Activity activity, ActivityRequestDTO request) {
        activity.setName(request.getName());
        activity.setBudgetAtCompletion(request.getBudgetAtCompletion());
        activity.setPlannedProgressPercentage(request.getPlannedProgressPercentage());
        activity.setActualProgressPercentage(request.getActualProgressPercentage());
        activity.setActualCost(request.getActualCost());
    }

    public ActivityResponseDTO toResponse(Activity activity) {
        User assignee = activity.getAssignedTo();
        return ActivityResponseDTO.builder()
                .id(activity.getId())
                .name(activity.getName())
                .projectId(activity.getProject() == null ? null : activity.getProject().getId())
                .budgetAtCompletion(activity.getBudgetAtCompletion())
                .plannedProgressPercentage(activity.getPlannedProgressPercentage())
                .actualProgressPercentage(activity.getActualProgressPercentage())
                .actualCost(activity.getActualCost())
                .assignedUserId(assignee == null ? null : assignee.getId())
                .assignedUsername(assignee == null ? null : assignee.getUsername())
                .createdBy(activity.getCreatedBy())
                .createdAt(activity.getCreatedAt())
                .lastModifiedBy(activity.getLastModifiedBy())
                .lastModifiedAt(activity.getLastModifiedAt())
                .build();
    }
}
