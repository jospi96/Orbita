import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { TenantStore } from './tenant';

/** Aggiunge l'header X-Tenant-ID a tutte le chiamate /api (tranne quelle di piattaforma). */
export const tenantInterceptor: HttpInterceptorFn = (req, next) => {
  const tenantId = inject(TenantStore).tenantId();
  if (!tenantId || !req.url.startsWith('/api/') || req.url.startsWith('/api/platform/')) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { 'X-Tenant-ID': tenantId } }));
};
