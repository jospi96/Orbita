import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { TenantStore } from '@core/tenant/tenant.store';
import { CompanyOutlet } from './company-outlet';

let created = 0;

@Component({
  selector: 'app-work-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: 'Pagina di lavoro',
})
class WorkPage {
  constructor() {
    created++;
  }
}

function login(superAdmin: boolean): void {
  localStorage.setItem(
    'orbita.session',
    JSON.stringify({
      accessToken: 'a',
      refreshToken: 'r',
      user: {
        id: 'u1',
        email: 'chi@orbita.test',
        displayName: 'Chi lavora',
        tenantId: superAdmin ? null : 't1',
        superAdmin,
        roles: [],
        permissions: [],
        memberships: [],
      },
    }),
  );
}

describe('CompanyOutlet', () => {
  beforeEach(() => {
    localStorage.clear();
    created = 0;
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          {
            path: '',
            component: CompanyOutlet,
            children: [
              { path: 'lavoro', component: WorkPage },
              { path: 'impostazioni', component: WorkPage, data: { platform: true } },
            ],
          },
        ]),
      ],
    });
  });

  it('chiede al super admin di scegliere un’azienda e riparte quando la cambia', async () => {
    login(true);
    const harness = await RouterTestingHarness.create('/lavoro');
    const page = () => harness.routeNativeElement!.textContent;
    await harness.fixture.whenStable();
    expect(page()).toContain("Scegli un'azienda");
    expect(created).toBe(0);

    TestBed.inject(TenantStore).set('t1');
    await harness.fixture.whenStable();
    expect(page()).toContain('Pagina di lavoro');
    expect(created).toBe(1);

    TestBed.inject(TenantStore).set('t2');
    await harness.fixture.whenStable();
    expect(created).toBe(2);
  });

  it('lascia aperte le pagine della piattaforma e quelle di chi ha una sola azienda', async () => {
    login(true);
    const harness = await RouterTestingHarness.create('/impostazioni');
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement!.textContent).toContain('Pagina di lavoro');
    await TestBed.inject(Router).navigateByUrl('/lavoro');
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement!.textContent).toContain("Scegli un'azienda");
  });

  it('non chiede nulla allo staff', async () => {
    login(false);
    const harness = await RouterTestingHarness.create('/lavoro');
    await harness.fixture.whenStable();
    expect(harness.routeNativeElement!.textContent).toContain('Pagina di lavoro');
  });
});
