import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';
import { AGENDA_PERMISSIONS } from '@core/auth/home-path';

export default [
  {
    path: '',
    title: 'Agenda',
    canActivate: [permissionGuard(...AGENDA_PERMISSIONS)],
    loadComponent: () => import('./agenda-page').then((m) => m.AgendaPage),
  },
] satisfies Routes;
