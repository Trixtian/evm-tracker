import { Activity, ActivityEvm } from './activity.model';
import { EvmMetrics } from './evm-metrics.model';

/** Mirrors ProjectRequestDTO. */
export interface ProjectRequest {
  name: string;
  description: string | null;
}

/** Mirrors ProjectResponseDTO, returned by create and update. */
export interface Project {
  id: number;
  name: string;
  description: string | null;
  createdAt: string;
  activities: Activity[];
}

/** Mirrors ProjectEvmResponseDTO, returned by the read endpoints. */
export interface ProjectEvm {
  id: number;
  name: string;
  description: string | null;
  createdAt: string;
  activities: ActivityEvm[];
  consolidatedMetrics: EvmMetrics;
}
