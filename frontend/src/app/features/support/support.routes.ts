import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Assistenza',
    canActivate: [permissionGuard('SUPPORT_MANAGE')],
    loadComponent: () => import('./support-page').then((m) => m.SupportPage),
  },
] satisfies Routes;
