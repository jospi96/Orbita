import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { API_BASE } from '../api.config';
import { AuthSession, PUBLIC_AUTH_URLS } from './auth-session';

/**
 * Aggiunge il token alle chiamate /api. Su 401 prova un rinnovo e ripete la richiesta una volta;
 * se anche il rinnovo fallisce chiude la sessione e porta al login.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(AuthSession);
  const router = inject(Router);
  const token = session.accessToken();
  if (!token || !req.url.startsWith(`${API_BASE}/`) || PUBLIC_AUTH_URLS.includes(req.url)) {
    return next(req);
  }
  return next(withToken(req, token)).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) {
        return throwError(() => error);
      }
      return session.refresh().pipe(
        switchMap((fresh) => next(withToken(req, fresh))),
        catchError((refreshError: unknown) => {
          session.clear();
          void router.navigate(['/login'], { queryParams: { redirect: router.url } });
          return throwError(() => refreshError);
        }),
      );
    }),
  );
};

function withToken(req: HttpRequest<unknown>, token: string): HttpRequest<unknown> {
  return req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}
