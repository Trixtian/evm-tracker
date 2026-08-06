export type CostPerformanceStatus = 'UNDER_BUDGET' | 'ON_BUDGET' | 'OVER_BUDGET' | 'NOT_APPLICABLE';

export type SchedulePerformanceStatus =
  | 'AHEAD_OF_SCHEDULE'
  | 'ON_SCHEDULE'
  | 'BEHIND_SCHEDULE'
  | 'NOT_APPLICABLE';

/**
 * Mirrors EvmMetricsDTO. Indices and estimates are nullable on purpose: the API
 * reports null when the underlying division is undefined, and the UI must render
 * that as "no calculable" rather than as zero.
 */
export interface EvmMetrics {
  budgetAtCompletion: number;
  actualCost: number;
  plannedValue: number;
  earnedValue: number;
  costVariance: number;
  scheduleVariance: number;
  costPerformanceIndex: number | null;
  schedulePerformanceIndex: number | null;
  estimateAtCompletion: number | null;
  varianceAtCompletion: number | null;
  costPerformanceStatus: CostPerformanceStatus;
  costPerformanceStatusLabel: string;
  schedulePerformanceStatus: SchedulePerformanceStatus;
  schedulePerformanceStatusLabel: string;
}
