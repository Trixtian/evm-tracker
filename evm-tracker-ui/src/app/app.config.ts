import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, LOCALE_ID } from '@angular/core';
import { provideAnimations } from '@angular/platform-browser/animations';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';

import { APP_ROUTES } from './app.routes';
import { httpErrorInterceptor } from './core/interceptors/http-error.interceptor';

// Amount and percentage formatting must match the Spanish status labels served by the API.
registerLocaleData(localeEs);

export const appConfig: ApplicationConfig = {
  providers: [
    // withComponentInputBinding lets route params arrive as component inputs.
    provideRouter(APP_ROUTES, withComponentInputBinding()),
    provideHttpClient(withFetch(), withInterceptors([httpErrorInterceptor])),
    // PrimeNG overlays and table transitions rely on Angular animations.
    provideAnimations(),
    MessageService,
    ConfirmationService,
    { provide: LOCALE_ID, useValue: 'es' }
  ]
};
