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
