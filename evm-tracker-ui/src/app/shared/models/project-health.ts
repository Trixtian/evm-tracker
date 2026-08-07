import { EvmMetrics } from './evm-metrics.model';

/**
 * How a project is doing, reduced to one bucket.
 *
 * Shared by the dashboard chart and the project list so both classify identically: the donut
 * links into the list with one of these values, and the list must resolve it the same way or
 * the counts would not match what the user just clicked.
 */
export type ProjectHealth = 'healthy' | 'over-budget' | 'behind-schedule' | 'not-applicable';

export const PROJECT_HEALTH_LABELS: Readonly<Record<ProjectHealth, string>> = {
  healthy: 'En rango o mejor',
  'over-budget': 'Sobre presupuesto',
  'behind-schedule': 'Atrasados',
  'not-applicable': 'Sin datos suficientes'
};

/** Query parameter used to carry the selection from the dashboard to the project list. */
export const PROJECT_HEALTH_PARAM = 'estado';

const PARITY = 1;

export function isProjectHealth(value: string | null): value is ProjectHealth {
  return value !== null && value in PROJECT_HEALTH_LABELS;
}

/**
 * Cost is checked before schedule on purpose: a project that is both over budget and late
 * belongs in the more expensive bucket, and every project lands in exactly one.
 */
export function resolveProjectHealth(metrics: EvmMetrics): ProjectHealth {
  if (metrics.costPerformanceIndex === null && metrics.schedulePerformanceIndex === null) {
    return 'not-applicable';
  }
  if (isBelowParity(metrics.costPerformanceIndex)) {
    return 'over-budget';
  }
  if (isBelowParity(metrics.schedulePerformanceIndex)) {
    return 'behind-schedule';
  }
  return 'healthy';
}

function isBelowParity(index: number | null): boolean {
  return index !== null && index < PARITY;
}
