import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Prenota',
    data: { cover: true },
    loadComponent: () => import('./booking-page').then((m) => m.BookingPage),
  },
] satisfies Routes;
