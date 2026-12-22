import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Dotazioni',
    canActivate: [permissionGuard('EQUIPMENT_MANAGE')],
    loadComponent: () => import('./equipment-page').then((m) => m.EquipmentPage),
  },
] satisfies Routes;
