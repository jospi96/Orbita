import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Prenota',
    loadComponent: () => import('./booking-page').then((m) => m.BookingPage),
  },
] satisfies Routes;
