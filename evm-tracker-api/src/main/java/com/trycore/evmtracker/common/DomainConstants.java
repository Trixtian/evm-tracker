package com.trycore.evmtracker.common;

/**
 * Shared literals for column mapping and bean validation.
 * Annotation attributes require compile-time constants, so these are Strings.
 */
public final class DomainConstants {

    public static final String MINIMUM_PERCENTAGE = "0.00";
    public static final String MAXIMUM_PERCENTAGE = "100.00";
    public static final String MINIMUM_MONETARY_AMOUNT = "0.00";

    public static final int MONETARY_PRECISION = 19;
    public static final int MONETARY_SCALE = 4;
    public static final int PERCENTAGE_PRECISION = 5;
    public static final int PERCENTAGE_SCALE = 2;

    public static final int PROJECT_NAME_MAX_LENGTH = 150;
    public static final int PROJECT_DESCRIPTION_MAX_LENGTH = 1000;
    public static final int ACTIVITY_NAME_MAX_LENGTH = 150;

    private DomainConstants() {
        throw new UnsupportedOperationException("Constants holder must not be instantiated");
    }
}
