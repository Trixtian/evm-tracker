import { RoleName } from './user.model';

/** Mirrors LoginRequestDTO. */
export interface LoginRequest {
  username: string;
  password: string;
}

/** Mirrors AuthenticationResponseDTO. */
export interface AuthenticationResult {
  token: string;
  expiresInSeconds: number;
  username: string;
  fullName: string | null;
  role: RoleName;
}

/** What the app keeps about the signed-in user between page loads. */
export interface AuthenticatedSession {
  token: string;
  username: string;
  fullName: string | null;
  role: RoleName;
}
