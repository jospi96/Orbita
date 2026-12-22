import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Accedi',
    data: { platform: true },
    loadComponent: () => import('./login-page').then((m) => m.LoginPage),
  },
] satisfies Routes;
