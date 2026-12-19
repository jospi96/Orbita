import {
  ApplicationConfig,
  LOCALE_ID,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import localeIt from '@angular/common/locales/it';
import { routes } from './app.routes';
import { authInterceptor } from '@core/auth/auth.interceptor';
import { tenantInterceptor } from '@core/tenant/tenant.interceptor';
import { ThemeService } from '@core/theme/theme.service';

registerLocaleData(localeIt);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding()),
    provideHttpClient(withInterceptors([authInterceptor, tenantInterceptor])),
    { provide: LOCALE_ID, useValue: 'it-IT' },
    // Il tema si carica subito, prima che compaia la prima pagina.
    provideAppInitializer(() => {
      inject(ThemeService);
    }),
  ],
};
