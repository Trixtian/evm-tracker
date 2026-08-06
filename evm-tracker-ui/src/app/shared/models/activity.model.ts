import { EvmMetrics } from './evm-metrics.model';

/** Mirrors ActivityRequestDTO. The owning project travels in the URL, not in the body. */
export interface ActivityRequest {
  name: string;
  budgetAtCompletion: number;
  plannedProgressPercentage: number;
  actualProgressPercentage: number;
  actualCost: number;
}

/** Mirrors ActivityResponseDTO. */
export interface Activity {
  id: number;
  name: string;
  projectId: number | null;
  budgetAtCompletion: number;
  plannedProgressPercentage: number;
  actualProgressPercentage: number;
  actualCost: number;
  createdAt: string;
}

/** Mirrors ActivityEvmResponseDTO. */
export interface ActivityEvm extends Activity {
  metrics: EvmMetrics;
}
