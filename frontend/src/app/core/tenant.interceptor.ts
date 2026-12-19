import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { TenantStore } from './tenant';
import { API_BASE } from './api.config';
import { AuthSession } from './auth/auth-session';

/**
 * Aggiunge X-Tenant-ID alle chiamate /api. Per lo staff il salone e' gia' nel token e l'header non
 * serve; lo mandano solo il super admin (salone scelto) e i clienti anonimi (salone del link).
 */
export const tenantInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(AuthSession);
  const tenantId = inject(TenantStore).tenantId();
  const staffWithTenant = session.loggedIn() && !session.superAdmin();
  if (
    !tenantId ||
    staffWithTenant ||
    !req.url.startsWith(`${API_BASE}/`) ||
    req.url.startsWith(`${API_BASE}/platform/`) ||
    req.url.startsWith(`${API_BASE}/auth/`)
  ) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { 'X-Tenant-ID': tenantId } }));
};
