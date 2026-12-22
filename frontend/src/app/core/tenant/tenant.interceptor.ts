import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { API_BASE, isCustomerAreaRequest } from '@core/api/api.config';
import { AuthSession } from '@core/auth/auth-session';
import { TenantStore } from './tenant.store';

export const TENANT_HEADER = 'X-Tenant-ID';

/**
 * Aggiunge X-Tenant-ID alle chiamate /api. Per lo staff il salone e' gia' nel token e l'header non
 * serve; lo mandano solo il super admin (salone scelto) e i clienti (salone del link),
 * anche quando nello stesso browser c'e' un accesso dello staff.
 */
export const tenantInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(AuthSession);
  const tenantId = inject(TenantStore).tenantId();
  const staffWithTenant = session.loggedIn() && !session.superAdmin();
  if (
    !tenantId ||
    (staffWithTenant && !isCustomerAreaRequest(req.url)) ||
    !req.url.startsWith(`${API_BASE}/`) ||
    req.url.startsWith(`${API_BASE}/platform/`) ||
    req.url.startsWith(`${API_BASE}/auth/`)
  ) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { [TENANT_HEADER]: tenantId } }));
};
