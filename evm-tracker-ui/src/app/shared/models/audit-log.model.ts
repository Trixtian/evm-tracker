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

/**
 * The API keeps its enum in English, as every other contract does. Translation is a
 * presentation concern, so it lives here rather than in the stored data.
 */
export const AUDIT_ACTION_LABELS: Readonly<Record<AuditAction, string>> = {
  CREATE: 'Creación',
  UPDATE: 'Actualización',
  DELETE: 'Eliminación',
  LOGIN: 'Inicio de sesión'
};

/** Entity names as written by the backend, mapped to what a user reads. */
export const AUDIT_ENTITY_LABELS: Readonly<Record<string, string>> = {
  Project: 'Proyecto',
  Activity: 'Actividad',
  User: 'Usuario',
  Authentication: 'Autenticación'
};

export function auditActionLabel(action: AuditAction): string {
  return AUDIT_ACTION_LABELS[action] ?? action;
}

/** Falls back to the raw name so a new entity type shows up instead of disappearing. */
export function auditEntityLabel(entityType: string): string {
  return AUDIT_ENTITY_LABELS[entityType] ?? entityType;
}
