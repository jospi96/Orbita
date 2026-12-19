import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { tokenResponse } from '@core/testing/fixtures';
import { AuthSession } from './auth-session';
import { authGuard, permissionGuard, superAdminGuard } from './auth.guards';
import { CurrentUser } from './auth.models';

describe('auth guards', () => {
  const route = {} as ActivatedRouteSnapshot;
  const state = { url: '/agenda' } as RouterStateSnapshot;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  function loginAs(user: Partial<CurrentUser>): void {
    TestBed.inject(AuthSession).login('anna@salone.it', 'segreta-123').subscribe();
    TestBed.inject(HttpTestingController)
      .expectOne('/api/v1/auth/login')
      .flush(tokenResponse(user));
  }

  function run(guard: typeof authGuard): boolean | string {
    const result = TestBed.runInInjectionContext(() => guard(route, state));
    return result instanceof UrlTree
      ? TestBed.inject(Router).serializeUrl(result)
      : (result as boolean);
  }

  it('sends anonymous visitors to the login and back', () => {
    expect(run(authGuard)).toBe('/login?redirect=%2Fagenda');
    expect(run(superAdminGuard)).toBe('/login?redirect=%2Fagenda');
  });

  it('checks permissions for staff', () => {
    loginAs({ permissions: ['AGENDA_EDIT_OWN'] });
    expect(run(authGuard)).toBe(true);
    expect(run(permissionGuard('AGENDA_EDIT_OWN', 'AGENDA_EDIT_ALL'))).toBe(true);
    expect(run(permissionGuard('USERS_MANAGE'))).toBe('/');
    expect(run(superAdminGuard)).toBe('/');
  });

  it('lets the super admin in', () => {
    loginAs({ superAdmin: true, tenantId: null });
    expect(run(superAdminGuard)).toBe(true);
  });
});
