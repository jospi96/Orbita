import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthSession } from '@core/auth/auth-session';
import { Permission } from '@core/auth/auth.models';
import { PersonnelPage } from './personnel-page';

async function open(permissions: Permission[]) {
  await TestBed.configureTestingModule({
    imports: [PersonnelPage],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: AuthSession, useValue: { can: (p: Permission) => permissions.includes(p) } },
    ],
  }).compileComponents();
  const fixture = TestBed.createComponent(PersonnelPage);
  await fixture.whenStable();
  const http = TestBed.inject(HttpTestingController);
  http
    .expectOne((r) => r.url.endsWith('/workforce/employees'))
    .flush([
      {
        id: 'e1',
        kind: 'EMPLOYEE',
        firstName: 'Ada',
        lastName: 'Rossi',
        jobTitle: 'Analista',
        skills: 'Java',
        managerId: null,
        active: true,
      },
    ]);
  return { fixture, http, element: fixture.nativeElement as HTMLElement };
}

describe('PersonnelPage', () => {
  it('hides salaries from who can only manage people', async () => {
    const { fixture, http, element } = await open(['PERSONNEL_MANAGE']);
    await fixture.whenStable();
    http.expectNone((r) => r.url.endsWith('/pay/alerts'));
    expect(element.textContent).toContain('Rossi Ada');
    expect(element.querySelectorAll('[role=tab]').length).toBe(2);
    expect(element.textContent).not.toContain('Contratto e costo');
  });

  it('shows who is below the minimum to who manages salaries', async () => {
    const { fixture, http, element } = await open(['PERSONNEL_MANAGE', 'SALARIES_MANAGE']);
    http
      .expectOne((r) => r.url.endsWith('/pay/alerts'))
      .flush([
        {
          employeeId: 'e1',
          employeeName: 'Ada Rossi',
          agreementName: 'Commercio',
          level: 'III',
          basePay: 2024.38,
          minimum: 2070.63,
          from: '2027-02-01',
          upcoming: true,
        },
      ]);
    await fixture.whenStable();
    expect(element.querySelectorAll('[role=tab]').length).toBe(4);
    expect(element.textContent).toContain('Paghe da adeguare');
    expect(element.textContent).toContain('2.070,63');
  });
});
