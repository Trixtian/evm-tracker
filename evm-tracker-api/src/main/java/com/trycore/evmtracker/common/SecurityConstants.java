package com.trycore.evmtracker.common;

/** Literals shared between the security configuration and the @PreAuthorize expressions. */
public final class SecurityConstants {

    /** Spring Security expects authorities to carry this prefix for hasRole() to match. */
    public static final String ROLE_PREFIX = "ROLE_";

    public static final String ADMIN_ROLE = "ADMIN";
    public static final String GESTOR_ROLE = "GESTOR";

    public static final String HAS_ROLE_ADMIN = "hasRole('" + ADMIN_ROLE + "')";

    public static final String AUTHORIZATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";

    public static final String ROLE_CLAIM = "role";

    public static final int USERNAME_MAX_LENGTH = 60;
    public static final int FULL_NAME_MAX_LENGTH = 120;
    public static final int PASSWORD_MIN_LENGTH = 8;
    public static final int PASSWORD_MAX_LENGTH = 100;

    private SecurityConstants() {
        throw new UnsupportedOperationException("Constants holder must not be instantiated");
    }
}
