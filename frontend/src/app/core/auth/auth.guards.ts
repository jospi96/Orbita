import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthSession } from './auth-session';
import { Permission } from './auth.models';

/** Pagine dello staff: senza sessione porta al login e poi torna qui. */
export const authGuard: CanActivateFn = (_route, state) => {
  const session = inject(AuthSession);
  return (
    session.loggedIn() ||
    inject(Router).createUrlTree(['/login'], { queryParams: { redirect: state.url } })
  );
};

/** Serve almeno uno dei permessi indicati. Il super admin li ha tutti. */
export function permissionGuard(...permissions: Permission[]): CanActivateFn {
  return (route, state) => {
    const session = inject(AuthSession);
    if (!session.loggedIn()) {
      return authGuard(route, state);
    }
    return session.canAny(permissions) || inject(Router).createUrlTree(['/']);
  };
}

export const superAdminGuard: CanActivateFn = (route, state) => {
  const session = inject(AuthSession);
  if (!session.loggedIn()) {
    return authGuard(route, state);
  }
  return session.superAdmin() || inject(Router).createUrlTree(['/']);
};
