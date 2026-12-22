import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthSession } from './auth-session';
import { tokenResponse } from '@core/testing/fixtures';
import { TokenResponse } from './auth.models';

describe('authInterceptor', () => {
  let client: HttpClient;
  let http: HttpTestingController;
  let session: AuthSession;

  const tokens: TokenResponse = { ...tokenResponse({ permissions: [] }), accessToken: 'vecchio' };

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

  it('leaves the customer calls without the staff token', () => {
    client.get('/api/v1/customer-area/account').subscribe();
    const area = http.expectOne('/api/v1/customer-area/account');
    expect(area.request.headers.has('Authorization')).toBe(false);
    area.flush({});

    let status = 0;
    client.post('/api/v1/shop/account/login', {}).subscribe({ error: (e) => (status = e.status) });

    const request = http.expectOne('/api/v1/shop/account/login');
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush(null, { status: 401, statusText: 'Unauthorized' });

    http.expectNone('/api/v1/auth/refresh');
    expect(status).toBe(401);
    expect(session.loggedIn()).toBe(true);
  });
});
