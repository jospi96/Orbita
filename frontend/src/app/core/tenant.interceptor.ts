import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { TenantStore } from './tenant';
import { API_BASE } from './api.config';

/** Aggiunge l'header X-Tenant-ID a tutte le chiamate /api (tranne quelle di piattaforma). */
export const tenantInterceptor: HttpInterceptorFn = (req, next) => {
  const tenantId = inject(TenantStore).tenantId();
  if (!tenantId || !req.url.startsWith(`${API_BASE}/`) || req.url.startsWith(`${API_BASE}/platform/`)) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { 'X-Tenant-ID': tenantId } }));
};
