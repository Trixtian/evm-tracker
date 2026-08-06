import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { MessageService } from 'primeng/api';
import { catchError, throwError } from 'rxjs';

import { ApiError } from '../../shared/models/api-error.model';

const TOAST_LIFETIME_MILLISECONDS = 6000;
const NETWORK_ERROR_STATUS = 0;
const NETWORK_ERROR_MESSAGE = 'No se pudo contactar con el servidor';
const UNKNOWN_ERROR_MESSAGE = 'Ocurrió un error inesperado';

/**
 * Single place where API failures become user-visible feedback.
 * The error is rethrown so each caller can still decide what to do with its own state.
 */
export const httpErrorInterceptor: HttpInterceptorFn = (request, next) => {
  const messageService = inject(MessageService);

  return next(request).pipe(
    catchError((response: HttpErrorResponse) => {
      messageService.add({
        severity: 'error',
        summary: `Error ${response.status || ''}`.trim(),
        detail: describe(response),
        life: TOAST_LIFETIME_MILLISECONDS
      });
      return throwError(() => response);
    })
  );
};

function describe(response: HttpErrorResponse): string {
  if (response.status === NETWORK_ERROR_STATUS) {
    return NETWORK_ERROR_MESSAGE;
  }

  const apiError = response.error as ApiError | null;
  if (!apiError) {
    return UNKNOWN_ERROR_MESSAGE;
  }

  // Validation failures carry a field map that is far more useful than the generic message.
  const fieldViolations = apiError.errors ? Object.values(apiError.errors) : [];
  if (fieldViolations.length > 0) {
    return fieldViolations.join('. ');
  }

  return apiError.message || UNKNOWN_ERROR_MESSAGE;
}
