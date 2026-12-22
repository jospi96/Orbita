import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Consulenza',
    canActivate: [permissionGuard('CONSULTING_MANAGE')],
    loadComponent: () => import('./consulting-page').then((m) => m.ConsultingPage),
  },
] satisfies Routes;
