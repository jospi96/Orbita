import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';
import { SHOP_PERMISSIONS } from '@core/auth/home-path';

export default [
  {
    path: '',
    title: 'Negozio online · E-commerce',
    canActivate: [permissionGuard(...SHOP_PERMISSIONS)],
    loadComponent: () => import('./storefront-page').then((m) => m.StorefrontPage),
  },
] satisfies Routes;
