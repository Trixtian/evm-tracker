package com.trycore.evmtracker.domain;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Human-readable reading of the Schedule Performance Index (SPI). */
@Getter
@RequiredArgsConstructor
public enum SchedulePerformanceStatus {

    AHEAD_OF_SCHEDULE("Adelantado"),
    ON_SCHEDULE("A tiempo"),
    BEHIND_SCHEDULE("Atrasado"),
    NOT_APPLICABLE("No calculable");

    private final String label;

    /** A null index means the division was undefined, not that the schedule is on track. */
    public static SchedulePerformanceStatus fromIndex(BigDecimal schedulePerformanceIndex) {
        if (schedulePerformanceIndex == null) {
            return NOT_APPLICABLE;
        }
        int comparisonToParity = schedulePerformanceIndex.compareTo(BigDecimal.ONE);
        if (comparisonToParity > 0) {
            return AHEAD_OF_SCHEDULE;
        }
        if (comparisonToParity < 0) {
            return BEHIND_SCHEDULE;
        }
        return ON_SCHEDULE;
    }
}
