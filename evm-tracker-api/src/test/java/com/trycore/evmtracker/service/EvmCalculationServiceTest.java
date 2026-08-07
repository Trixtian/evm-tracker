package com.trycore.evmtracker.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;

import com.trycore.evmtracker.common.EvmConstants;
import com.trycore.evmtracker.domain.CostPerformanceStatus;
import com.trycore.evmtracker.domain.SchedulePerformanceStatus;
import com.trycore.evmtracker.dto.response.ActivityEvmResponseDTO;
import com.trycore.evmtracker.dto.response.EvmMetricsDTO;
import com.trycore.evmtracker.dto.response.ProjectEvmResponseDTO;
import com.trycore.evmtracker.entity.Activity;
import com.trycore.evmtracker.entity.Project;

@DisplayName("EvmCalculationService")
class EvmCalculationServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long ACTIVITY_ID = 10L;
    private static final String PROJECT_NAME = "Core Banking Migration";
    private static final String ACTIVITY_NAME = "Data migration scripts";

    private EvmCalculationService evmCalculationService;

    @BeforeEach
    void setUp() {
        evmCalculationService = new EvmCalculationService();
    }

    @Nested
    @DisplayName("Activity indicators")
    class ActivityIndicators {

        @Test
        @DisplayName("computes every indicator for an activity that is over budget and behind schedule")
        void calculatesIndicatorsForUnderperformingActivity() {
            Activity activity = activityOf("100000", "50", "40", "45000");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(new BigDecimal("100000.00"), metrics.getBudgetAtCompletion()),
                    () -> assertEquals(new BigDecimal("45000.00"), metrics.getActualCost()),
                    () -> assertEquals(new BigDecimal("50000.00"), metrics.getPlannedValue()),
                    () -> assertEquals(new BigDecimal("40000.00"), metrics.getEarnedValue()),
                    () -> assertEquals(new BigDecimal("-5000.00"), metrics.getCostVariance()),
                    () -> assertEquals(new BigDecimal("-10000.00"), metrics.getScheduleVariance()),
                    () -> assertEquals(new BigDecimal("0.89"), metrics.getCostPerformanceIndex()),
                    () -> assertEquals(new BigDecimal("0.80"), metrics.getSchedulePerformanceIndex()),
                    () -> assertEquals(new BigDecimal("112359.55"), metrics.getEstimateAtCompletion()),
                    () -> assertEquals(new BigDecimal("-12359.55"), metrics.getVarianceAtCompletion()),
                    () -> assertEquals(CostPerformanceStatus.OVER_BUDGET, metrics.getCostPerformanceStatus()),
                    () -> assertEquals(SchedulePerformanceStatus.BEHIND_SCHEDULE,
                            metrics.getSchedulePerformanceStatus()));
        }

        @Test
        @DisplayName("reports parity when spending and progress match the plan exactly")
        void calculatesIndicatorsForActivityOnPlan() {
            Activity activity = activityOf("1000", "50", "50", "500");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(new BigDecimal("0.00"), metrics.getCostVariance()),
                    () -> assertEquals(new BigDecimal("0.00"), metrics.getScheduleVariance()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX, metrics.getCostPerformanceIndex()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX, metrics.getSchedulePerformanceIndex()),
                    () -> assertEquals(new BigDecimal("1000.00"), metrics.getEstimateAtCompletion()),
                    () -> assertEquals(new BigDecimal("0.00"), metrics.getVarianceAtCompletion()),
                    () -> assertEquals(CostPerformanceStatus.ON_BUDGET, metrics.getCostPerformanceStatus()),
                    () -> assertEquals(SchedulePerformanceStatus.ON_SCHEDULE,
                            metrics.getSchedulePerformanceStatus()));
        }

        @Test
        @DisplayName("reports savings and progress ahead of plan")
        void calculatesIndicatorsForOverperformingActivity() {
            Activity activity = activityOf("1000", "40", "60", "500");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(new BigDecimal("400.00"), metrics.getPlannedValue()),
                    () -> assertEquals(new BigDecimal("600.00"), metrics.getEarnedValue()),
                    () -> assertEquals(new BigDecimal("100.00"), metrics.getCostVariance()),
                    () -> assertEquals(new BigDecimal("200.00"), metrics.getScheduleVariance()),
                    () -> assertEquals(new BigDecimal("1.20"), metrics.getCostPerformanceIndex()),
                    () -> assertEquals(new BigDecimal("1.50"), metrics.getSchedulePerformanceIndex()),
                    () -> assertEquals(new BigDecimal("833.33"), metrics.getEstimateAtCompletion()),
                    () -> assertEquals(new BigDecimal("166.67"), metrics.getVarianceAtCompletion()),
                    () -> assertEquals(CostPerformanceStatus.UNDER_BUDGET, metrics.getCostPerformanceStatus()),
                    () -> assertEquals(SchedulePerformanceStatus.AHEAD_OF_SCHEDULE,
                            metrics.getSchedulePerformanceStatus()));
        }

        @Test
        @DisplayName("copies the activity attributes alongside the indicators")
        void mapsActivityAttributes() {
            Activity activity = activityOf("1000", "50", "50", "500");

            ActivityEvmResponseDTO response = evmCalculationService.calculateActivityEvm(activity);

            assertAll(
                    () -> assertEquals(ACTIVITY_ID, response.getId()),
                    () -> assertEquals(ACTIVITY_NAME, response.getName()),
                    () -> assertEquals(PROJECT_ID, response.getProjectId()),
                    () -> assertEquals(new BigDecimal("1000.00"), response.getBudgetAtCompletion()),
                    () -> assertEquals(new BigDecimal("50.00"), response.getPlannedProgressPercentage()),
                    () -> assertEquals(new BigDecimal("50.00"), response.getActualProgressPercentage()),
                    () -> assertEquals(new BigDecimal("500.00"), response.getActualCost()),
                    () -> assertNotNull(response.getCreatedAt()));
        }

        @Test
        @DisplayName("leaves the project id empty for an activity not yet attached to a project")
        void mapsNullProjectIdForDetachedActivity() {
            Activity activity = activityOf("1000", "50", "50", "500");
            activity.setProject(null);

            assertNull(evmCalculationService.calculateActivityEvm(activity).getProjectId());
        }

        @Test
        @DisplayName("rounds half up to two decimals")
        void roundsHalfUpToTwoDecimals() {
            // 100.05 * 50% = 50.025, which must round up to 50.03 rather than truncate to 50.02.
            Activity activity = activityOf("100.05", "50", "50", "100");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(new BigDecimal("50.03"), metrics.getPlannedValue()),
                    () -> assertEquals(new BigDecimal("50.03"), metrics.getEarnedValue()),
                    () -> assertEquals(EvmConstants.MONETARY_SCALE, metrics.getEarnedValue().scale()),
                    () -> assertEquals(EvmConstants.INDEX_SCALE, metrics.getCostPerformanceIndex().scale()));
        }
    }

    @Nested
    @DisplayName("Zero divisor edge cases")
    class ZeroDivisorEdgeCases {

        @Test
        @DisplayName("treats zero cost with zero earned value as neutral cost performance")
        void returnsNeutralCostIndexWhenNothingSpentAndNothingEarned() {
            Activity activity = activityOf("1000", "50", "0", "0");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX, metrics.getCostPerformanceIndex()),
                    () -> assertEquals(CostPerformanceStatus.ON_BUDGET, metrics.getCostPerformanceStatus()),
                    () -> assertEquals(new BigDecimal("1000.00"), metrics.getEstimateAtCompletion()),
                    () -> assertEquals(new BigDecimal("0.00"), metrics.getSchedulePerformanceIndex()),
                    () -> assertEquals(SchedulePerformanceStatus.BEHIND_SCHEDULE,
                            metrics.getSchedulePerformanceStatus()));
        }

        @Test
        @DisplayName("leaves cost indicators undefined when progress was earned at zero cost")
        void returnsUndefinedCostIndexWhenEarnedValueHasNoCost() {
            Activity activity = activityOf("1000", "50", "40", "0");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertNull(metrics.getCostPerformanceIndex()),
                    () -> assertNull(metrics.getEstimateAtCompletion()),
                    () -> assertNull(metrics.getVarianceAtCompletion()),
                    () -> assertEquals(CostPerformanceStatus.NOT_APPLICABLE, metrics.getCostPerformanceStatus()),
                    () -> assertEquals(CostPerformanceStatus.NOT_APPLICABLE.getLabel(),
                            metrics.getCostPerformanceStatusLabel()),
                    // The schedule side stays computable and must not be dragged down with it.
                    () -> assertEquals(new BigDecimal("0.80"), metrics.getSchedulePerformanceIndex()));
        }

        @Test
        @DisplayName("treats a null actual cost as zero cost")
        void treatsNullActualCostAsZero() {
            Activity activity = activityOf("1000", "50", "50", null);

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, metrics.getActualCost()),
                    () -> assertEquals(new BigDecimal("500.00"), metrics.getCostVariance()),
                    () -> assertNull(metrics.getCostPerformanceIndex()));
        }

        @Test
        @DisplayName("treats null progress percentages as zero progress")
        void treatsNullProgressPercentagesAsZero() {
            Activity activity = activityOf("1000", null, null, "250");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, metrics.getPlannedValue()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, metrics.getEarnedValue()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX, metrics.getSchedulePerformanceIndex()));
        }

        @Test
        @DisplayName("treats a zero plan with zero progress as on schedule")
        void returnsNeutralScheduleIndexWhenNothingPlannedAndNothingEarned() {
            Activity activity = activityOf("1000", "0", "0", "0");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, metrics.getPlannedValue()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX, metrics.getSchedulePerformanceIndex()),
                    () -> assertEquals(SchedulePerformanceStatus.ON_SCHEDULE,
                            metrics.getSchedulePerformanceStatus()));
        }

        @Test
        @DisplayName("leaves the schedule index undefined when progress was made against a zero plan")
        void returnsUndefinedScheduleIndexWhenNothingWasPlanned() {
            Activity activity = activityOf("1000", "0", "30", "100");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertNull(metrics.getSchedulePerformanceIndex()),
                    () -> assertEquals(SchedulePerformanceStatus.NOT_APPLICABLE,
                            metrics.getSchedulePerformanceStatus()),
                    () -> assertEquals(SchedulePerformanceStatus.NOT_APPLICABLE.getLabel(),
                            metrics.getSchedulePerformanceStatusLabel()),
                    // Cost indicators remain fully defined.
                    () -> assertEquals(new BigDecimal("3.00"), metrics.getCostPerformanceIndex()),
                    () -> assertEquals(new BigDecimal("333.33"), metrics.getEstimateAtCompletion()));
        }

        @Test
        @DisplayName("leaves the estimate undefined when cost was incurred with no earned value")
        void returnsUndefinedEstimateWhenCostPerformanceIndexIsZero() {
            Activity activity = activityOf("1000", "50", "0", "500");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(new BigDecimal("0.00"), metrics.getCostPerformanceIndex()),
                    () -> assertEquals(CostPerformanceStatus.OVER_BUDGET, metrics.getCostPerformanceStatus()),
                    () -> assertNull(metrics.getEstimateAtCompletion()),
                    () -> assertNull(metrics.getVarianceAtCompletion()));
        }

        @Test
        @DisplayName("handles an activity with a zero budget without failing")
        void handlesZeroBudgetActivity() {
            Activity activity = activityOf("0", "50", "50", "0");

            EvmMetricsDTO metrics = evmCalculationService.calculateActivityEvm(activity).getMetrics();

            assertAll(
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, metrics.getPlannedValue()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, metrics.getEarnedValue()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX, metrics.getCostPerformanceIndex()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, metrics.getEstimateAtCompletion()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, metrics.getVarianceAtCompletion()));
        }
    }

    @Nested
    @DisplayName("Project consolidation")
    class ProjectConsolidation {

        @Test
        @DisplayName("recomputes consolidated indicators from the summed base values")
        void consolidatesIndicatorsAcrossActivities() {
            Project project = projectWith(
                    activityOf("1000", "100", "100", "900"),
                    activityOf("2000", "50", "25", "600"));

            ProjectEvmResponseDTO response = evmCalculationService.calculateProjectEvm(project);
            EvmMetricsDTO consolidated = response.getConsolidatedMetrics();

            assertAll(
                    () -> assertEquals(2, response.getActivities().size()),
                    () -> assertEquals(new BigDecimal("3000.00"), consolidated.getBudgetAtCompletion()),
                    () -> assertEquals(new BigDecimal("1500.00"), consolidated.getActualCost()),
                    () -> assertEquals(new BigDecimal("2000.00"), consolidated.getPlannedValue()),
                    () -> assertEquals(new BigDecimal("1500.00"), consolidated.getEarnedValue()),
                    () -> assertEquals(new BigDecimal("0.00"), consolidated.getCostVariance()),
                    () -> assertEquals(new BigDecimal("-500.00"), consolidated.getScheduleVariance()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX, consolidated.getCostPerformanceIndex()),
                    () -> assertEquals(new BigDecimal("0.75"), consolidated.getSchedulePerformanceIndex()),
                    () -> assertEquals(new BigDecimal("3000.00"), consolidated.getEstimateAtCompletion()),
                    () -> assertEquals(new BigDecimal("0.00"), consolidated.getVarianceAtCompletion()),
                    () -> assertEquals(CostPerformanceStatus.ON_BUDGET, consolidated.getCostPerformanceStatus()),
                    () -> assertEquals(SchedulePerformanceStatus.BEHIND_SCHEDULE,
                            consolidated.getSchedulePerformanceStatus()));
        }

        @Test
        @DisplayName("consolidates from summed values rather than averaging the activity indices")
        void consolidatesWithoutAveragingIndices() {
            // Averaging the two CPIs (1.11 and 0.83) would give 0.97, not the correct 1.00.
            Project project = projectWith(
                    activityOf("1000", "100", "100", "900"),
                    activityOf("2000", "50", "25", "600"));

            ProjectEvmResponseDTO response = evmCalculationService.calculateProjectEvm(project);

            assertAll(
                    () -> assertEquals(new BigDecimal("1.11"),
                            response.getActivities().get(0).getMetrics().getCostPerformanceIndex()),
                    () -> assertEquals(new BigDecimal("0.83"),
                            response.getActivities().get(1).getMetrics().getCostPerformanceIndex()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX,
                            response.getConsolidatedMetrics().getCostPerformanceIndex()));
        }

        @Test
        @DisplayName("returns zeroed neutral indicators for a project with no activities")
        void consolidatesEmptyProject() {
            Project project = projectWith();

            ProjectEvmResponseDTO response = evmCalculationService.calculateProjectEvm(project);
            EvmMetricsDTO consolidated = response.getConsolidatedMetrics();

            assertAll(
                    () -> assertTrue(response.getActivities().isEmpty()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, consolidated.getBudgetAtCompletion()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, consolidated.getActualCost()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, consolidated.getPlannedValue()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, consolidated.getEarnedValue()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, consolidated.getCostVariance()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, consolidated.getScheduleVariance()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX, consolidated.getCostPerformanceIndex()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX, consolidated.getSchedulePerformanceIndex()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, consolidated.getEstimateAtCompletion()),
                    () -> assertEquals(EvmConstants.ZERO_AMOUNT, consolidated.getVarianceAtCompletion()));
        }

        @Test
        @DisplayName("treats a null activity collection as an empty project")
        void consolidatesProjectWithNullActivityCollection() {
            Project project = projectWith();
            project.setActivities(null);

            ProjectEvmResponseDTO response = evmCalculationService.calculateProjectEvm(project);

            assertAll(
                    () -> assertTrue(response.getActivities().isEmpty()),
                    () -> assertEquals(EvmConstants.NEUTRAL_INDEX,
                            response.getConsolidatedMetrics().getCostPerformanceIndex()));
        }

        @Test
        @DisplayName("skips null entries inside the activity collection")
        void skipsNullActivityEntries() {
            Project project = projectWith(activityOf("1000", "50", "50", "500"));
            project.getActivities().add(null);

            ProjectEvmResponseDTO response = evmCalculationService.calculateProjectEvm(project);

            assertEquals(1, response.getActivities().size());
        }

        @Test
        @DisplayName("copies the project attributes alongside the indicators")
        void mapsProjectAttributes() {
            Project project = projectWith(activityOf("1000", "50", "50", "500"));

            ProjectEvmResponseDTO response = evmCalculationService.calculateProjectEvm(project);

            assertAll(
                    () -> assertEquals(PROJECT_ID, response.getId()),
                    () -> assertEquals(PROJECT_NAME, response.getName()),
                    () -> assertNotNull(response.getDescription()),
                    () -> assertNotNull(response.getCreatedAt()));
        }
    }

    @Nested
    @DisplayName("Status interpretation")
    class StatusInterpretation {

        @ParameterizedTest(name = "CPI {0} reads as {1}")
        @CsvSource({
                "1.20, UNDER_BUDGET",
                "1.00, ON_BUDGET",
                "0.80, OVER_BUDGET",
                "0.00, OVER_BUDGET"
        })
        void interpretsCostPerformanceIndex(BigDecimal index, CostPerformanceStatus expectedStatus) {
            assertEquals(expectedStatus, CostPerformanceStatus.fromIndex(index));
        }

        @ParameterizedTest(name = "SPI {0} reads as {1}")
        @CsvSource({
                "1.50, AHEAD_OF_SCHEDULE",
                "1.00, ON_SCHEDULE",
                "0.75, BEHIND_SCHEDULE",
                "0.00, BEHIND_SCHEDULE"
        })
        void interpretsSchedulePerformanceIndex(BigDecimal index, SchedulePerformanceStatus expectedStatus) {
            assertEquals(expectedStatus, SchedulePerformanceStatus.fromIndex(index));
        }

        @ParameterizedTest
        @NullSource
        void interpretsUndefinedCostIndexAsNotApplicable(BigDecimal undefinedIndex) {
            assertAll(
                    () -> assertEquals(CostPerformanceStatus.NOT_APPLICABLE,
                            CostPerformanceStatus.fromIndex(undefinedIndex)),
                    () -> assertEquals(SchedulePerformanceStatus.NOT_APPLICABLE,
                            SchedulePerformanceStatus.fromIndex(undefinedIndex)));
        }

        @ParameterizedTest
        @EnumSource(CostPerformanceStatus.class)
        void everyCostStatusExposesALabel(CostPerformanceStatus status) {
            assertFalse(status.getLabel().isBlank());
        }

        @ParameterizedTest
        @EnumSource(SchedulePerformanceStatus.class)
        void everyScheduleStatusExposesALabel(SchedulePerformanceStatus status) {
            assertFalse(status.getLabel().isBlank());
        }
    }

    @Nested
    @DisplayName("Argument validation")
    class ArgumentValidation {

        @Test
        @DisplayName("rejects a null activity")
        void rejectsNullActivity() {
            assertThrows(NullPointerException.class, () -> evmCalculationService.calculateActivityEvm(null));
        }

        @Test
        @DisplayName("rejects a null project")
        void rejectsNullProject() {
            assertThrows(NullPointerException.class, () -> evmCalculationService.calculateProjectEvm(null));
        }
    }

    private Activity activityOf(String budgetAtCompletion,
                                String plannedProgressPercentage,
                                String actualProgressPercentage,
                                String actualCost) {
        Activity activity = Activity.builder()
                .id(ACTIVITY_ID)
                .name(ACTIVITY_NAME)
                .budgetAtCompletion(decimalOrNull(budgetAtCompletion))
                .plannedProgressPercentage(decimalOrNull(plannedProgressPercentage))
                .actualProgressPercentage(decimalOrNull(actualProgressPercentage))
                .actualCost(decimalOrNull(actualCost))
                .createdAt(LocalDateTime.now())
                .build();
        activity.setProject(baseProject());
        return activity;
    }

    private Project projectWith(Activity... activities) {
        Project project = baseProject();
        project.setActivities(new ArrayList<>());
        List.of(activities).forEach(project::addActivity);
        return project;
    }

    private Project baseProject() {
        return Project.builder()
                .id(PROJECT_ID)
                .name(PROJECT_NAME)
                .description("Migration of the legacy core banking platform")
                .createdAt(LocalDateTime.now())
                .build();
    }

    private BigDecimal decimalOrNull(String value) {
        return value == null ? null : new BigDecimal(value);
    }
}
