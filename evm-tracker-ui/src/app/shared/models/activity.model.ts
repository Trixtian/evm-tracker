import { EvmMetrics } from './evm-metrics.model';

/** Mirrors ActivityRequestDTO. The owning project travels in the URL, not in the body. */
export interface ActivityRequest {
  name: string;
  budgetAtCompletion: number;
  plannedProgressPercentage: number;
  actualProgressPercentage: number;
  actualCost: number;
  /** Null clears the assignment. Assigning a user does not grant them project access. */
  assignedUserId: number | null;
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
  assignedUserId: number | null;
  assignedUsername: string | null;
  createdBy: string | null;
  createdAt: string;
  lastModifiedBy?: string | null;
  lastModifiedAt?: string | null;
}

/** Mirrors ActivityEvmResponseDTO. */
export interface ActivityEvm extends Activity {
  metrics: EvmMetrics;
}
