package com.trycore.evmtracker.service;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.trycore.evmtracker.domain.ProjectAccessLevel;
import com.trycore.evmtracker.entity.Project;
import com.trycore.evmtracker.entity.User;
import com.trycore.evmtracker.repository.ActivityRepository;
import com.trycore.evmtracker.security.AuthenticatedUserProvider;

import lombok.RequiredArgsConstructor;

/**
 * Single definition of who may reach a project and with how much power:
 * an ADMIN reaches everything, an owner controls their own projects, and a GESTOR assigned
 * to at least one activity collaborates on that project in read-only mode.
 */
@Component
@RequiredArgsConstructor
public class ProjectAccessPolicy {

    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final ActivityRepository activityRepository;

    /** Empty when the user has no route to the project at all. */
    public Optional<ProjectAccessLevel> resolveAccessLevel(Project project) {
        if (authenticatedUserProvider.isCurrentUserAdmin()) {
            return Optional.of(ProjectAccessLevel.ADMINISTRATOR);
        }

        User currentUser = authenticatedUserProvider.requireCurrentUser();
        if (isOwnedBy(project, currentUser)) {
            return Optional.of(ProjectAccessLevel.OWNER);
        }

        // Checked last because it is the only branch that costs a query.
        boolean collaborates = project.getId() != null
                && activityRepository.existsByProjectIdAndAssignedToId(project.getId(), currentUser.getId());
        return collaborates ? Optional.of(ProjectAccessLevel.COLLABORATOR) : Optional.empty();
    }

    private boolean isOwnedBy(Project project, User user) {
        return project.getOwner() != null && user.getId().equals(project.getOwner().getId());
    }
}
