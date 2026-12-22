import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Gestione personale',
    canActivate: [permissionGuard('PERSONNEL_MANAGE')],
    loadComponent: () => import('./personnel-page').then((m) => m.PersonnelPage),
  },
] satisfies Routes;
