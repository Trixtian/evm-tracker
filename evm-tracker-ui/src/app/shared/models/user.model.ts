export type RoleName = 'ADMIN' | 'GESTOR';

/** Mirrors UserResponseDTO. No credential material ever crosses the wire. */
export interface AppUser {
  id: number;
  username: string;
  fullName: string | null;
  role: RoleName;
  enabled: boolean;
  createdBy: string | null;
  createdDate: string | null;
}

/** Mirrors CreateUserRequestDTO. */
export interface CreateUserRequest {
  username: string;
  password: string;
  fullName: string | null;
  role: RoleName;
}

/** Mirrors AssignRoleRequestDTO. */
export interface AssignRoleRequest {
  role: RoleName;
}

/**
 * Mirrors UpdateUserRequestDTO. The username is absent on purpose: it identifies the account
 * in every audit entry, so it is not editable.
 */
export interface UpdateUserRequest {
  fullName: string | null;
  role: RoleName;
  /** Null keeps the current password; a value resets it. */
  password: string | null;
}
