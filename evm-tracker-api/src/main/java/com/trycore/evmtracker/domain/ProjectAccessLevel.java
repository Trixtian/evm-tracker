package com.trycore.evmtracker.domain;

/**
 * How much of a project the current user may reach.
 *
 * The three levels are ordered by decreasing power, and every permission question in the
 * application is answered from here, so the rule lives in exactly one place.
 */
public enum ProjectAccessLevel {

    /** ADMIN role: reaches every project and every activity. */
    ADMINISTRATOR(true),

    /** Owns the project: full control over it and all of its activities. */
    OWNER(true),

    /**
     * Assigned to at least one activity of a project they do not own. Reads the project
     * header, and only sees and edits the activities assigned to them.
     */
    COLLABORATOR(false);

    private final boolean fullControl;

    ProjectAccessLevel(boolean fullControl) {
        this.fullControl = fullControl;
    }

    /** Renaming or deleting a project is reserved for its owner and for administrators. */
    public boolean allowsProjectManagement() {
        return fullControl;
    }

    /** A collaborator never sees or edits an activity assigned to somebody else. */
    public boolean allowsEveryActivity() {
        return fullControl;
    }
}
