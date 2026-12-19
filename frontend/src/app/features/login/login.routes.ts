import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Accedi',
    loadComponent: () => import('./login-page').then((m) => m.LoginPage),
  },
] satisfies Routes;
