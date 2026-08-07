import { Activity, ActivityEvm } from './activity.model';
import { EvmMetrics } from './evm-metrics.model';

/**
 * Mirrors ProjectAccessLevel. COLLABORATOR means the user was assigned work inside a project
 * they do not own: they read the header and only their own activities.
 */
export type ProjectAccessLevel = 'ADMINISTRATOR' | 'OWNER' | 'COLLABORATOR';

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
  ownerUsername: string | null;
  createdBy: string | null;
  createdAt: string;
  lastModifiedBy?: string | null;
  lastModifiedAt?: string | null;
  activities: Activity[];
}

/** Mirrors ProjectEvmResponseDTO, returned by the read endpoints. */
export interface ProjectEvm {
  id: number;
  name: string;
  description: string | null;
  ownerUsername: string | null;
  createdBy: string | null;
  createdAt: string;
  accessLevel: ProjectAccessLevel;
  /** Computed server-side from accessLevel, so the permission rule is not restated here. */
  canManageProject: boolean;
  /** Only the activities the caller is allowed to see. */
  activities: ActivityEvm[];
  /** Computed over the activities present above, never over the ones that were filtered out. */
  consolidatedMetrics: EvmMetrics;
}
