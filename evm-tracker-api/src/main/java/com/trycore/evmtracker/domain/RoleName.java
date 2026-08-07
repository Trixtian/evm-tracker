package com.trycore.evmtracker.domain;

/** The two roles the application recognises. Stored as text so the database stays readable. */
public enum RoleName {

    /** Sees and manages every project and activity, plus user administration and audit logs. */
    ADMIN,

    /** Sees and manages only the projects they own. */
    GESTOR
}
