export type AuditAction = 'CREATE' | 'UPDATE' | 'DELETE' | 'LOGIN';

/** Mirrors AuditLogResponseDTO. */
export interface AuditLogEntry {
  id: number;
  username: string;
  action: AuditAction;
  entityType: string;
  entityId: number | null;
  detail: string | null;
  occurredAt: string;
}
