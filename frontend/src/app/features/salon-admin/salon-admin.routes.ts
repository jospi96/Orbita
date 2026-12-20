import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { authGuard } from '@core/auth/auth.guards';
import { AuthSession } from '@core/auth/auth-session';
import { canManageSalon } from '@core/auth/home-path';

/** Solo per le aziende con l'agenda: un negozio non ha servizi, staff e orari da gestire qui. */
const salonAdminGuard: CanActivateFn = (route, state) => {
  const session = inject(AuthSession);
  if (!session.loggedIn()) {
    return authGuard(route, state);
  }
  return canManageSalon(session) || inject(Router).createUrlTree(['/']);
};

export default [
  {
    path: '',
    title: 'Gestione salone',
    canActivate: [salonAdminGuard],
    loadComponent: () => import('./salon-admin-page').then((m) => m.SalonAdminPage),
  },
] satisfies Routes;
