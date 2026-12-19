import { Routes } from '@angular/router';
import { superAdminGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Impostazioni',
    canActivate: [superAdminGuard],
    loadComponent: () => import('./settings-page').then((m) => m.SettingsPage),
  },
] satisfies Routes;
