package com.trycore.evmtracker.domain;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Human-readable reading of the Cost Performance Index (CPI). */
@Getter
@RequiredArgsConstructor
public enum CostPerformanceStatus {

    UNDER_BUDGET("Bajo presupuesto"),
    ON_BUDGET("En presupuesto"),
    OVER_BUDGET("Sobre presupuesto"),
    NOT_APPLICABLE("No calculable");

    private final String label;

    /** A null index means the division was undefined, not that performance is neutral. */
    public static CostPerformanceStatus fromIndex(BigDecimal costPerformanceIndex) {
        if (costPerformanceIndex == null) {
            return NOT_APPLICABLE;
        }
        int comparisonToParity = costPerformanceIndex.compareTo(BigDecimal.ONE);
        if (comparisonToParity > 0) {
            return UNDER_BUDGET;
        }
        if (comparisonToParity < 0) {
            return OVER_BUDGET;
        }
        return ON_BUDGET;
    }
}
