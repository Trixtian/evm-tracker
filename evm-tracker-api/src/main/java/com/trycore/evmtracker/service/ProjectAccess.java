package com.trycore.evmtracker.service;

import com.trycore.evmtracker.domain.ProjectAccessLevel;
import com.trycore.evmtracker.entity.Project;

/**
 * A project together with what the current user is allowed to do with it.
 * Returned as one value so a caller can never use the entity without the decision that
 * authorised it.
 */
public record ProjectAccess(Project project, ProjectAccessLevel level) {

    public boolean allowsProjectManagement() {
        return level.allowsProjectManagement();
    }

    public boolean allowsEveryActivity() {
        return level.allowsEveryActivity();
    }
}
