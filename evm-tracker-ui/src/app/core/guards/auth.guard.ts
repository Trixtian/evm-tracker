import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from '../services/auth.service';

const LOGIN_ROUTE = '/login';
const DASHBOARD_ROUTE = '/dashboard';

/** Blocks a route when there is no session, remembering where the user was heading. */
export const authGuard: CanActivateFn = (_route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  return authService.isAuthenticated()
    ? true
    : router.createUrlTree([LOGIN_ROUTE], { queryParams: { redirectTo: state.url } });
};

/** Keeps an already authenticated user away from the login screen. */
export const guestGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  return authService.isAuthenticated() ? router.createUrlTree([DASHBOARD_ROUTE]) : true;
};
