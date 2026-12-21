import { Routes } from '@angular/router';
import { permissionGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Catalogo · E-commerce',
    canActivate: [permissionGuard('PRODUCTS_MANAGE', 'EXTENSIONS_MANAGE')],
    loadComponent: () => import('./catalog-page').then((m) => m.CatalogPage),
  },
] satisfies Routes;
