import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Report · E-commerce',
    canActivate: [permissionGuard('REPORTS_VIEW')],
    loadComponent: () => import('./reports-page').then((m) => m.ReportsPage),
  },
] satisfies Routes;
