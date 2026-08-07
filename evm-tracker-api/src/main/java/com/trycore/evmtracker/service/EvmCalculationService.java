package com.trycore.evmtracker.service;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.trycore.evmtracker.common.EvmConstants;
import com.trycore.evmtracker.domain.CostPerformanceStatus;
import com.trycore.evmtracker.domain.SchedulePerformanceStatus;
import com.trycore.evmtracker.dto.response.ActivityEvmResponseDTO;
import com.trycore.evmtracker.dto.response.EvmMetricsDTO;
import com.trycore.evmtracker.dto.response.ProjectEvmResponseDTO;
import com.trycore.evmtracker.entity.Activity;
import com.trycore.evmtracker.entity.Project;

/**
 * Pure Earned Value Management calculations. Holds no repository and performs no I/O,
 * which keeps the formulas unit-testable without a Spring context or a database.
 */
@Service
public class EvmCalculationService {

    private static final String NULL_ACTIVITY_MESSAGE = "Activity must not be null";
    private static final String NULL_PROJECT_MESSAGE = "Project must not be null";

    public ActivityEvmResponseDTO calculateActivityEvm(Activity activity) {
        Objects.requireNonNull(activity, NULL_ACTIVITY_MESSAGE);

        BigDecimal budgetAtCompletion = toAmount(activity.getBudgetAtCompletion());
        BigDecimal actualCost = toAmount(activity.getActualCost());
        BigDecimal plannedValue = applyPercentage(budgetAtCompletion, activity.getPlannedProgressPercentage());
        BigDecimal earnedValue = applyPercentage(budgetAtCompletion, activity.getActualProgressPercentage());

        return ActivityEvmResponseDTO.builder()
                .id(activity.getId())
                .name(activity.getName())
                .projectId(activity.getProject() == null ? null : activity.getProject().getId())
                .budgetAtCompletion(budgetAtCompletion)
                .plannedProgressPercentage(toAmount(activity.getPlannedProgressPercentage()))
                .actualProgressPercentage(toAmount(activity.getActualProgressPercentage()))
                .actualCost(actualCost)
                .assignedUserId(activity.getAssignedTo() == null ? null : activity.getAssignedTo().getId())
                .assignedUsername(activity.getAssignedTo() == null
                        ? null
                        : activity.getAssignedTo().getUsername())
                .createdBy(activity.getCreatedBy())
                .createdAt(activity.getCreatedAt())
                .metrics(buildMetrics(budgetAtCompletion, actualCost, plannedValue, earnedValue))
                .build();
    }

    public ProjectEvmResponseDTO calculateProjectEvm(Project project) {
        Objects.requireNonNull(project, NULL_PROJECT_MESSAGE);

        List<Activity> activities = project.getActivities() == null
                ? Collections.emptyList()
                : project.getActivities();

        List<ActivityEvmResponseDTO> calculatedActivities = activities.stream()
                .filter(Objects::nonNull)
                .map(this::calculateActivityEvm)
                .toList();

        return ProjectEvmResponseDTO.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .ownerUsername(project.getOwner() == null ? null : project.getOwner().getUsername())
                .createdBy(project.getCreatedBy())
                .createdAt(project.getCreatedAt())
                .activities(calculatedActivities)
                .consolidatedMetrics(consolidate(calculatedActivities))
                .build();
    }

    /**
     * Project indicators are recomputed from the summed base values rather than
     * averaged from the activity indices, which would weight small activities equally.
     *
     * Public because a collaborator only sees part of a project, and the indicators shown
     * must describe exactly the activities on screen: the caller re-consolidates the subset.
     */
    public EvmMetricsDTO consolidate(List<ActivityEvmResponseDTO> calculatedActivities) {
        BigDecimal totalBudgetAtCompletion = EvmConstants.ZERO_AMOUNT;
        BigDecimal totalActualCost = EvmConstants.ZERO_AMOUNT;
        BigDecimal totalPlannedValue = EvmConstants.ZERO_AMOUNT;
        BigDecimal totalEarnedValue = EvmConstants.ZERO_AMOUNT;

        for (ActivityEvmResponseDTO calculatedActivity : calculatedActivities) {
            EvmMetricsDTO metrics = calculatedActivity.getMetrics();
            totalBudgetAtCompletion = totalBudgetAtCompletion.add(metrics.getBudgetAtCompletion());
            totalActualCost = totalActualCost.add(metrics.getActualCost());
            totalPlannedValue = totalPlannedValue.add(metrics.getPlannedValue());
            totalEarnedValue = totalEarnedValue.add(metrics.getEarnedValue());
        }

        return buildMetrics(totalBudgetAtCompletion, totalActualCost, totalPlannedValue, totalEarnedValue);
    }

    private EvmMetricsDTO buildMetrics(BigDecimal budgetAtCompletion,
                                       BigDecimal actualCost,
                                       BigDecimal plannedValue,
                                       BigDecimal earnedValue) {

        BigDecimal costPerformanceIndex = divideAsIndex(earnedValue, actualCost);
        BigDecimal schedulePerformanceIndex = divideAsIndex(earnedValue, plannedValue);
        BigDecimal estimateAtCompletion = calculateEstimateAtCompletion(budgetAtCompletion, costPerformanceIndex);
        BigDecimal varianceAtCompletion = estimateAtCompletion == null
                ? null
                : budgetAtCompletion.subtract(estimateAtCompletion);

        CostPerformanceStatus costStatus = CostPerformanceStatus.fromIndex(costPerformanceIndex);
        SchedulePerformanceStatus scheduleStatus = SchedulePerformanceStatus.fromIndex(schedulePerformanceIndex);

        return EvmMetricsDTO.builder()
                .budgetAtCompletion(budgetAtCompletion)
                .actualCost(actualCost)
                .plannedValue(plannedValue)
                .earnedValue(earnedValue)
                .costVariance(earnedValue.subtract(actualCost))
                .scheduleVariance(earnedValue.subtract(plannedValue))
                .costPerformanceIndex(costPerformanceIndex)
                .schedulePerformanceIndex(schedulePerformanceIndex)
                .estimateAtCompletion(estimateAtCompletion)
                .varianceAtCompletion(varianceAtCompletion)
                .costPerformanceStatus(costStatus)
                .costPerformanceStatusLabel(costStatus.getLabel())
                .schedulePerformanceStatus(scheduleStatus)
                .schedulePerformanceStatusLabel(scheduleStatus.getLabel())
                .build();
    }

    /**
     * Zero divisor policy, applied to both CPI (EV/AC) and SPI (EV/PV):
     * 0/0 means nothing was planned and nothing was done, which is neutral performance,
     * so it yields 1.00. A positive numerator over a zero divisor is mathematically
     * undefined and returns null instead of a capped sentinel, so that a made-up value
     * never propagates into averages, charts or consolidated indicators.
     */
    private BigDecimal divideAsIndex(BigDecimal numerator, BigDecimal divisor) {
        if (isZero(divisor)) {
            return isZero(numerator) ? EvmConstants.NEUTRAL_INDEX : null;
        }
        return numerator.divide(divisor, EvmConstants.INDEX_SCALE, EvmConstants.ROUNDING_MODE);
    }

    /**
     * EAC = BAC / CPI. A CPI of exactly zero means cost was incurred with no earned value,
     * so the projected total is unbounded and reported as undefined.
     */
    private BigDecimal calculateEstimateAtCompletion(BigDecimal budgetAtCompletion, BigDecimal costPerformanceIndex) {
        if (costPerformanceIndex == null || isZero(costPerformanceIndex)) {
            return null;
        }
        return budgetAtCompletion.divide(costPerformanceIndex, EvmConstants.MONETARY_SCALE,
                EvmConstants.ROUNDING_MODE);
    }

    /** Multiplies before dividing so the percentage never loses precision to an early rounding. */
    private BigDecimal applyPercentage(BigDecimal amount, BigDecimal progressPercentage) {
        return amount.multiply(toAmount(progressPercentage))
                .divide(EvmConstants.PERCENTAGE_BASE, EvmConstants.MONETARY_SCALE, EvmConstants.ROUNDING_MODE);
    }

    /** Persisted columns are NOT NULL, but detached or in-flight entities may still carry nulls. */
    private BigDecimal toAmount(BigDecimal value) {
        return value == null
                ? EvmConstants.ZERO_AMOUNT
                : value.setScale(EvmConstants.MONETARY_SCALE, EvmConstants.ROUNDING_MODE);
    }

    private boolean isZero(BigDecimal value) {
        return value.compareTo(BigDecimal.ZERO) == 0;
    }
}
