import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';

import { AuthService } from '../services/auth.service';

const AUTHORIZATION_HEADER = 'Authorization';
const BEARER_PREFIX = 'Bearer ';
const LOGIN_ENDPOINT = '/auth/login';

/** Attaches the bearer token to every API call except the login exchange itself. */
export const jwtInterceptor: HttpInterceptorFn = (request, next) => {
  const token = inject(AuthService).token();

  if (!token || request.url.includes(LOGIN_ENDPOINT)) {
    return next(request);
  }

  return next(
    request.clone({ setHeaders: { [AUTHORIZATION_HEADER]: `${BEARER_PREFIX}${token}` } })
  );
};
