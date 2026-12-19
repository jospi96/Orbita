import { Routes } from '@angular/router';
import { authGuard, superAdminGuard } from './core/auth/auth.guards';

/** Ogni feature e' caricata in lazy: nuovi moduli = nuove rotte, senza toccare le altre. */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'prenota' },
  {
    path: 'prenota',
    title: 'Prenota',
    loadComponent: () => import('./features/booking/booking-page').then((m) => m.BookingPage),
  },
  {
    path: 'login',
    title: 'Accedi',
    loadComponent: () => import('./features/login/login-page').then((m) => m.LoginPage),
  },
  {
    path: 'agenda',
    title: 'Agenda',
    canActivate: [authGuard],
    loadComponent: () => import('./features/agenda/agenda-page').then((m) => m.AgendaPage),
  },
  {
    path: 'admin',
    title: 'Amministrazione',
    canActivate: [superAdminGuard],
    loadComponent: () => import('./features/admin/admin-page').then((m) => m.AdminPage),
  },
  { path: '**', redirectTo: 'prenota' },
];
