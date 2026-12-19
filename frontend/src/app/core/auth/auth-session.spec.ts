import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AuthSession } from './auth-session';
import { TokenResponse } from './auth.models';
import { TenantStore } from '../tenant';

describe('AuthSession', () => {
  let session: AuthSession;
  let http: HttpTestingController;

  const tokens: TokenResponse = {
    accessToken: 'access',
    refreshToken: 'refresh',
    tokenType: 'Bearer',
    expiresIn: 900,
    user: {
      id: 'u1',
      email: 'anna@salone.it',
      displayName: 'Anna',
      superAdmin: false,
      tenantId: 't1',
      roles: ['OPERATOR'],
      permissions: ['AGENDA_EDIT_OWN'],
      memberships: [{ tenantId: 't1', roles: ['OPERATOR'] }],
    },
  };

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    session = TestBed.inject(AuthSession);
    http = TestBed.inject(HttpTestingController);
  });

  it('stores the session and the salon after login', () => {
    session.login('anna@salone.it', 'segreta-123').subscribe();
    http.expectOne('/api/v1/auth/login').flush(tokens);

    expect(session.loggedIn()).toBe(true);
    expect(session.can('AGENDA_EDIT_OWN')).toBe(true);
    expect(session.can('USERS_MANAGE')).toBe(false);
    expect(TestBed.inject(TenantStore).tenantId()).toBe('t1');
  });

  it('shares one refresh between concurrent callers', () => {
    session.login('anna@salone.it', 'segreta-123').subscribe();
    http.expectOne('/api/v1/auth/login').flush(tokens);

    const results: string[] = [];
    session.refresh().subscribe((t) => results.push(t));
    session.refresh().subscribe((t) => results.push(t));
    http.expectOne('/api/v1/auth/refresh').flush({ ...tokens, accessToken: 'nuovo' });

    expect(results).toEqual(['nuovo', 'nuovo']);
    http.verify();
  });

  it('does not bring the session back when a refresh ends after logout', () => {
    session.login('anna@salone.it', 'segreta-123').subscribe();
    http.expectOne('/api/v1/auth/login').flush(tokens);

    session.refresh().subscribe();
    session.logout();
    http.expectOne('/api/v1/auth/logout').flush(null);
    http.expectOne('/api/v1/auth/refresh').flush({ ...tokens, accessToken: 'nuovo' });

    expect(session.loggedIn()).toBe(false);
    expect(localStorage.getItem('orbita.session')).toBeNull();
  });

  it('reports a missing session as an observable error', () => {
    let failed = false;
    session.refresh().subscribe({ error: () => (failed = true) });
    expect(failed).toBe(true);
  });

  it('forgets everything on logout', () => {
    session.login('anna@salone.it', 'segreta-123').subscribe();
    http.expectOne('/api/v1/auth/login').flush(tokens);

    session.logout();
    http.expectOne('/api/v1/auth/logout').flush(null);

    expect(session.loggedIn()).toBe(false);
    expect(localStorage.getItem('orbita.session')).toBeNull();
  });
});
