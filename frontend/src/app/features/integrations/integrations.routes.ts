import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Integrazioni · E-commerce',
    canActivate: [permissionGuard('INTEGRATIONS_MANAGE')],
    loadComponent: () => import('./integrations-page').then((m) => m.IntegrationsPage),
  },
] satisfies Routes;
