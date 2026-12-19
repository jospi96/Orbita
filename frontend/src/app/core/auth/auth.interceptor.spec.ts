import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthSession } from './auth-session';
import { TokenResponse } from './auth.models';

describe('authInterceptor', () => {
  let client: HttpClient;
  let http: HttpTestingController;
  let session: AuthSession;

  const tokens: TokenResponse = {
    accessToken: 'vecchio',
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
      permissions: [],
      memberships: [{ tenantId: 't1', roles: ['OPERATOR'] }],
    },
  };

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'login', children: [] }]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
    session = TestBed.inject(AuthSession);
    session.login('anna@salone.it', 'segreta-123').subscribe();
    http.expectOne('/api/v1/auth/login').flush(tokens);
  });

  it('keeps the session when the retried request fails for another reason', () => {
    let status = 0;
    client.get('/api/v1/users').subscribe({ error: (e) => (status = e.status) });

    http.expectOne('/api/v1/users').flush(null, { status: 401, statusText: 'Unauthorized' });
    http.expectOne('/api/v1/auth/refresh').flush({ ...tokens, accessToken: 'nuovo' });
    const retry = http.expectOne('/api/v1/users');
    expect(retry.request.headers.get('Authorization')).toBe('Bearer nuovo');
    retry.flush(null, { status: 403, statusText: 'Forbidden' });

    expect(status).toBe(403);
    expect(session.loggedIn()).toBe(true);
  });

  it('closes the session when the refresh fails', () => {
    client.get('/api/v1/users').subscribe({ error: () => undefined });

    http.expectOne('/api/v1/users').flush(null, { status: 401, statusText: 'Unauthorized' });
    http.expectOne('/api/v1/auth/refresh').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(session.loggedIn()).toBe(false);
  });
});
