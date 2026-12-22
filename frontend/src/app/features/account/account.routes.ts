import { Routes } from '@angular/router';
import { authGuard } from '@core/auth/auth.guards';

export default [
  {
    path: '',
    title: 'Il mio account',
    data: { platform: true },
    canActivate: [authGuard],
    loadComponent: () => import('./account-page').then((m) => m.AccountPage),
  },
] satisfies Routes;
