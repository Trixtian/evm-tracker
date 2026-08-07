import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AuthenticatedSession, AuthenticationResult, LoginRequest } from '../../shared/models/auth.model';
import { RoleName } from '../../shared/models/user.model';

const SESSION_STORAGE_KEY = 'evm-tracker.session';
const LOGIN_ROUTE = '/login';

/**
 * Owns the session. The token lives in localStorage so a page refresh does not log the user
 * out; that trades some XSS exposure for usability, which is acceptable for this application
 * and documented as a known limitation.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly httpClient = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly sessionSignal = signal<AuthenticatedSession | null>(readStoredSession());

  readonly session = this.sessionSignal.asReadonly();
  readonly isAuthenticated = computed(() => this.sessionSignal() !== null);
  readonly role = computed<RoleName | null>(() => this.sessionSignal()?.role ?? null);
  readonly isAdmin = computed(() => this.role() === 'ADMIN');
  readonly displayName = computed(() => {
    const current = this.sessionSignal();
    return current ? (current.fullName ?? current.username) : '';
  });

  login(request: LoginRequest): Observable<AuthenticationResult> {
    return this.httpClient
      .post<AuthenticationResult>(`${environment.apiBaseUrl}/auth/login`, request)
      .pipe(tap((result) => this.startSession(result)));
  }

  /** Called both by the user and by the interceptor when the server rejects the token. */
  logout(redirectToLogin = true): void {
    localStorage.removeItem(SESSION_STORAGE_KEY);
    this.sessionSignal.set(null);
    if (redirectToLogin) {
      void this.router.navigate([LOGIN_ROUTE]);
    }
  }

  token(): string | null {
    return this.sessionSignal()?.token ?? null;
  }

  private startSession(result: AuthenticationResult): void {
    const session: AuthenticatedSession = {
      token: result.token,
      username: result.username,
      fullName: result.fullName,
      role: result.role
    };
    localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    this.sessionSignal.set(session);
  }
}

/** A corrupted or hand-edited entry must not break bootstrapping, so parsing is defensive. */
function readStoredSession(): AuthenticatedSession | null {
  const raw = localStorage.getItem(SESSION_STORAGE_KEY);
  if (!raw) {
    return null;
  }
  try {
    const parsed = JSON.parse(raw) as Partial<AuthenticatedSession>;
    return parsed.token && parsed.username && parsed.role
      ? {
          token: parsed.token,
          username: parsed.username,
          fullName: parsed.fullName ?? null,
          role: parsed.role
        }
      : null;
  } catch {
    localStorage.removeItem(SESSION_STORAGE_KEY);
    return null;
  }
}
