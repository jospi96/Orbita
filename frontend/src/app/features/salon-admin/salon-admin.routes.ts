import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Gestione salone',
    canActivate: [permissionGuard('CATALOG_CONFIGURE', 'STAFF_MANAGE', 'LOCATIONS_CONFIGURE')],
    loadComponent: () => import('./salon-admin-page').then((m) => m.SalonAdminPage),
  },
] satisfies Routes;
