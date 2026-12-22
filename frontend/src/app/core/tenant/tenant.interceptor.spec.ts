import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AuthSession } from '@core/auth/auth-session';
import { tokenResponse } from '@core/testing/fixtures';
import { TENANT_HEADER, tenantInterceptor } from './tenant.interceptor';
import { TenantStore } from './tenant.store';

describe('tenantInterceptor', () => {
  let client: HttpClient;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([tenantInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
  });

  function headerOn(url: string): string | null {
    client.get(url).subscribe();
    const request = http.expectOne(url);
    request.flush(null);
    return request.request.headers.get(TENANT_HEADER);
  }

  it('sends the salon of the booking link for anonymous customers', () => {
    TestBed.inject(TenantStore).set('salone-1');
    expect(headerOn('/api/v1/locations')).toBe('salone-1');
    expect(headerOn('/api/v1/auth/login')).toBeNull();
    expect(headerOn('/api/v1/platform/tenants')).toBeNull();
  });

  it('leaves the header out for staff, whose salon is in the token', () => {
    TestBed.inject(AuthSession).login('anna@salone.it', 'segreta-123').subscribe();
    http.expectOne('/api/v1/auth/login').flush(tokenResponse());
    expect(headerOn('/api/v1/locations')).toBeNull();
    // L'area cliente non manda il token dello staff: il salone va detto.
    TestBed.inject(TenantStore).set('salone-2');
    expect(headerOn('/api/v1/customer-area/account')).toBe('salone-2');
  });
});
