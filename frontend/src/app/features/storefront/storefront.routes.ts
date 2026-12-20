import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Negozio online',
    canActivate: [permissionGuard('STOREFRONT_MANAGE')],
    loadComponent: () => import('./storefront-page').then((m) => m.StorefrontPage),
  },
] satisfies Routes;
