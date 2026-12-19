import { Routes } from '@angular/router';
import { superAdminGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Amministrazione',
    canActivate: [superAdminGuard],
    loadComponent: () => import('./admin-page').then((m) => m.AdminPage),
  },
] satisfies Routes;
