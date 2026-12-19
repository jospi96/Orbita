import { Routes } from '@angular/router';

/** Ogni feature e' caricata in lazy: nuovi moduli = nuove rotte, senza toccare le altre. */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'prenota' },
  {
    path: 'prenota',
    title: 'Prenota',
    loadComponent: () => import('./features/booking/booking-page').then((m) => m.BookingPage),
  },
  {
    path: 'agenda',
    title: 'Agenda',
    loadComponent: () => import('./features/agenda/agenda-page').then((m) => m.AgendaPage),
  },
  {
    path: 'admin',
    title: 'Amministrazione',
    loadComponent: () => import('./features/admin/admin-page').then((m) => m.AdminPage),
  },
  { path: '**', redirectTo: 'prenota' },
];
