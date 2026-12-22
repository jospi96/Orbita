import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Prenota',
    data: { cover: true },
    loadComponent: () => import('./booking-page').then((m) => m.BookingPage),
  },
  {
    path: 'account',
    title: 'Area cliente',
    loadComponent: () => import('./customer-account-page').then((m) => m.CustomerAccountPage),
  },
  {
    path: 'account/verify',
    title: 'Conferma email',
    data: { purpose: 'verify' },
    loadComponent: () => import('./customer-account-link').then((m) => m.CustomerAccountLinkPage),
  },
  {
    path: 'account/reset',
    title: 'Nuova password',
    data: { purpose: 'reset' },
    loadComponent: () => import('./customer-account-link').then((m) => m.CustomerAccountLinkPage),
  },
] satisfies Routes;
