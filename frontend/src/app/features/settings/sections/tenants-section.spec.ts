import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { TenantResponse } from '@core/api/generated/models';
import { TenantsSection } from './tenants-section';

const SALON: TenantResponse = {
  id: 't1',
  name: 'Salone Demo',
  sector: 'HAIRDRESSER',
  active: true,
  modules: ['AGENDA'],
  createdAt: '2026-01-01T00:00:00Z',
};

describe('TenantsSection', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TenantsSection],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('suspends a salon and adds a module', async () => {
    const fixture = TestBed.createComponent(TenantsSection);
    http.expectOne((r) => r.url.endsWith('/platform/tenants')).flush([SALON]);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;

    const suspend = Array.from(root.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === 'Sospendi',
    )!;
    suspend.click();
    http
      .expectOne((r) => r.method === 'POST' && r.url.endsWith('/platform/tenants/t1/suspend'))
      .flush({ ...SALON, active: false });
    await fixture.whenStable();
    expect(root.querySelector('.badge')?.textContent?.trim()).toBe('Sospeso');

    const cassa = root.querySelectorAll<HTMLInputElement>('input[type=checkbox]')[1];
    cassa.click();
    const request = http.expectOne((r) => r.url.endsWith('/platform/tenants/t1/modules'));
    expect(request.request.body).toEqual({ modules: ['AGENDA', 'CASSA'] });
    request.flush({ ...SALON, active: false, modules: ['AGENDA', 'CASSA'] });
  });
});
