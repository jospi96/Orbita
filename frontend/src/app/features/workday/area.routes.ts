import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';
import { AREA_PERMISSIONS } from '@core/auth/home-path';

export default [
  {
    path: '',
    title: 'Area personale',
    canActivate: [permissionGuard(...AREA_PERMISSIONS)],
    loadComponent: () => import('./area-page').then((m) => m.AreaPage),
  },
] satisfies Routes;
