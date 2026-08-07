import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { MessageService } from 'primeng/api';

import { RoleName } from '../../shared/models/user.model';
import { AuthService } from '../services/auth.service';

const DASHBOARD_ROUTE = '/dashboard';
const LOGIN_ROUTE = '/login';
const TOAST_LIFETIME_MILLISECONDS = 5000;
const FORBIDDEN_MESSAGE = 'Tu rol no tiene acceso a esa sección';

/**
 * Route-level role check. The backend enforces the same rule, so this only spares the user
 * a pointless round trip: hiding a link is never a substitute for server-side authorization.
 */
export function requireRole(...allowedRoles: RoleName[]): CanActivateFn {
  return () => {
    const authService = inject(AuthService);
    const router = inject(Router);
    const messageService = inject(MessageService);

    if (!authService.isAuthenticated()) {
      return router.createUrlTree([LOGIN_ROUTE]);
    }

    const currentRole = authService.role();
    if (currentRole && allowedRoles.includes(currentRole)) {
      return true;
    }

    messageService.add({
      severity: 'warn',
      summary: 'Acceso restringido',
      detail: FORBIDDEN_MESSAGE,
      life: TOAST_LIFETIME_MILLISECONDS
    });
    return router.createUrlTree([DASHBOARD_ROUTE]);
  };
}
