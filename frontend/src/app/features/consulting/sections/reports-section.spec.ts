import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthSession } from '@core/auth/auth-session';
import { Permission } from '@core/auth/auth.models';
import { ConsultingReportsSection } from './reports-section';

async function open(permissions: Permission[]) {
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: AuthSession, useValue: { can: (p: Permission) => permissions.includes(p) } },
    ],
  });
  const fixture = TestBed.createComponent(ConsultingReportsSection);
  await fixture.whenStable();
  const http = TestBed.inject(HttpTestingController);
  http
    .expectOne((r) => r.url.endsWith('/consulting/reports/UTILIZATION'))
    .flush({
      title: 'Ore fatturabili',
      subtitle: '',
      columns: [
        { label: 'Consulente', kind: 'TEXT' },
        { label: 'Interne', kind: 'HOURS' },
      ],
      rows: [['Ada', '7.50']],
      totals: [],
      notes: [],
    });
  await fixture.whenStable();
  return { fixture, http, element: fixture.nativeElement as HTMLElement };
}

describe('Report della consulenza', () => {
  it('does not offer margins without the permission on salaries', async () => {
    const { element } = await open(['CONSULTING_LEAD']);
    expect(element.querySelectorAll('option').length).toBe(2);
    expect(element.textContent).toContain('7,5');
  });

  it('asks for weeks instead of months for who is free', async () => {
    const { fixture, http, element } = await open(['CONSULTING_MANAGE', 'SALARIES_MANAGE']);
    const select = element.querySelector('select')!;
    expect(select.options.length).toBe(4);
    select.value = 'AVAILABILITY';
    select.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    const request = http.expectOne((r) => r.url.endsWith('/reports/AVAILABILITY'));
    expect(request.request.params.toString()).toBe('weeks=8');
  });
});
