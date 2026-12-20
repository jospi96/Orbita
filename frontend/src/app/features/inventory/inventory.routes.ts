import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Magazzino',
    canActivate: [permissionGuard('INVENTORY_MANAGE')],
    loadComponent: () => import('./inventory-page').then((m) => m.InventoryPage),
  },
] satisfies Routes;
