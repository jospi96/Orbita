import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Fatturazione',
    canActivate: [permissionGuard('INVOICES_READ')],
    loadComponent: () => import('./billing-page').then((m) => m.BillingPage),
  },
] satisfies Routes;
