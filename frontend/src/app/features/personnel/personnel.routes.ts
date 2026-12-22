import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';
import { PERSONNEL_PERMISSIONS } from '@core/auth/home-path';

export default [
  {
    path: '',
    title: 'Gestione personale',
    canActivate: [permissionGuard(...PERSONNEL_PERMISSIONS)],
    loadComponent: () => import('./personnel-page').then((m) => m.PersonnelPage),
  },
] satisfies Routes;
