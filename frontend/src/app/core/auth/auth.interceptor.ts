import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { API_BASE, isCustomerAreaRequest, isShopRequest } from '@core/api/api.config';
import { AuthSession, PUBLIC_AUTH_PATHS } from './auth-session';

/**
 * Aggiunge il token alle chiamate /api. Su 401 prova un rinnovo e ripete la richiesta una volta;
 * se anche il rinnovo fallisce chiude la sessione e porta al login. Le chiamate del negozio e
 * dell'area cliente restano senza token: le fa il cliente, e un 401 riguarda il suo account.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(AuthSession);
  const router = inject(Router);
  const token = session.accessToken();
  if (
    !token ||
    !req.url.startsWith(`${API_BASE}/`) ||
    isShopRequest(req.url) ||
    isCustomerAreaRequest(req.url) ||
    PUBLIC_AUTH_PATHS.includes(req.url)
  ) {
    return next(req);
  }
  return next(withToken(req, token)).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) {
        return throwError(() => error);
      }
      // Solo un rinnovo fallito chiude la sessione: un errore della richiesta ripetuta arriva al chiamante.
      return session.refresh().pipe(
        catchError((refreshError: unknown) => {
          session.clear();
          void router.navigate(['/login'], { queryParams: { redirect: router.url } });
          return throwError(() => refreshError);
        }),
        switchMap((fresh) => next(withToken(req, fresh))),
      );
    }),
  );
};

function withToken(req: HttpRequest<unknown>, token: string): HttpRequest<unknown> {
  return req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}
