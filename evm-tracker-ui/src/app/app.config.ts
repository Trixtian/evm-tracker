import { DATE_PIPE_DEFAULT_OPTIONS, registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, LOCALE_ID } from '@angular/core';
import { provideAnimations } from '@angular/platform-browser/animations';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';

import { APP_ROUTES } from './app.routes';
import { httpErrorInterceptor } from './core/interceptors/http-error.interceptor';
import { jwtInterceptor } from './core/interceptors/jwt.interceptor';

// Amount and percentage formatting must match the Spanish status labels served by the API.
registerLocaleData(localeEs);

export const appConfig: ApplicationConfig = {
  providers: [
    // withComponentInputBinding lets route params arrive as component inputs.
    provideRouter(APP_ROUTES, withComponentInputBinding()),
    provideHttpClient(
      withFetch(),
      // Order matters: the token is attached first, then failures are translated.
      withInterceptors([jwtInterceptor, httpErrorInterceptor])
    ),
    // PrimeNG overlays and table transitions rely on Angular animations.
    provideAnimations(),
    MessageService,
    ConfirmationService,
    { provide: LOCALE_ID, useValue: 'es' },
    {
      // Angular's DatePipe resolves offsets, not IANA names, so 'America/Bogota' would be
      // ignored. Colombia sits at UTC-5 all year with no daylight saving, which makes the
      // fixed offset both correct and stable.
      provide: DATE_PIPE_DEFAULT_OPTIONS,
      useValue: { timezone: '-0500', dateFormat: 'dd/MM/yyyy HH:mm' }
    }
  ]
};
