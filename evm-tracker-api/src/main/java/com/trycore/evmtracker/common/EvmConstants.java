package com.trycore.evmtracker.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Numeric policy for every Earned Value calculation.
 * Centralised so scale and rounding can never diverge between formulas.
 */
public final class EvmConstants {

    /** HALF_UP is the convention for financial reporting: 0.005 rounds to 0.01. */
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    public static final int MONETARY_SCALE = 2;
    public static final int INDEX_SCALE = 2;

    public static final BigDecimal PERCENTAGE_BASE = new BigDecimal("100");

    /** Returned when a performance index is a 0/0 case: nothing planned, nothing done. */
    public static final BigDecimal NEUTRAL_INDEX = BigDecimal.ONE.setScale(INDEX_SCALE);

    public static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(MONETARY_SCALE);

    private EvmConstants() {
        throw new UnsupportedOperationException("Constants holder must not be instantiated");
    }
}
