import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';
import { CONSULTING_PERMISSIONS } from '@core/auth/home-path';

export default [
  {
    path: '',
    title: 'Consulenza',
    canActivate: [permissionGuard(...CONSULTING_PERMISSIONS)],
    loadComponent: () => import('./consulting-page').then((m) => m.ConsultingPage),
  },
] satisfies Routes;
