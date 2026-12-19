import { Routes } from '@angular/router';
import { authGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Agenda',
    canActivate: [authGuard],
    loadComponent: () => import('./agenda-page').then((m) => m.AgendaPage),
  },
] satisfies Routes;
