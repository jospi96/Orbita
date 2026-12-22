import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Marketing · E-commerce',
    canActivate: [permissionGuard('MARKETING_MANAGE')],
    loadComponent: () => import('./marketing-page').then((m) => m.MarketingPage),
  },
] satisfies Routes;
