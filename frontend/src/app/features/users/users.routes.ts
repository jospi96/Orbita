import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Utenti e profili',
    data: { platform: true },
    canActivate: [permissionGuard('USERS_MANAGE')],
    loadComponent: () => import('./users-page').then((m) => m.UsersPage),
  },
] satisfies Routes;
