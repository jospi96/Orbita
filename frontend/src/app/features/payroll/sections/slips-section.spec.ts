import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SlipSummary } from '@core/api/generated/models';
import { SlipsSection } from './slips-section';

function slip(name: string, net: number, warnings: string[] = []): SlipSummary {
  return {
    employeeId: name,
    employeeName: name,
    kind: 'ORDINARY',
    agreementName: 'Commercio',
    warnings,
    totals: {
      gross: 2000,
      contributionBase: 2000,
      contributions: 183.8,
      taxable: 1816.2,
      netTax: 150,
      net,
      severance: 138,
      companyContributions: 600,
      companyCost: 2738,
    },
  };
}

describe('SlipsSection', () => {
  it('adds up the month and shows what to check', async () => {
    await TestBed.configureTestingModule({
      imports: [SlipsSection],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(SlipsSection);
    const http = TestBed.inject(HttpTestingController);
    http
      .expectOne((r) => /\/payroll\/months\/\d{4}-\d{2}-01$/.test(r.url))
      .flush([slip('Ada', 1666.2, ['Ore da approvare']), slip('Bea', 1000)]);
    fixture.detectChanges();
    const state = http.expectOne((r) => r.url.endsWith('/state'));
    state.flush({
      month: state.request.url.split('/').at(-2),
      state: 'OPEN',
      official: false,
      blocked: null,
      reopenable: false,
      closedAt: null,
      closedBy: null,
      publishedAt: null,
    });
    await fixture.whenStable();
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('tbody')?.textContent).toContain('Ore da approvare');
    expect(element.querySelector('tfoot')?.textContent).toMatch(/2\.666,20/);
    expect(element.textContent).toContain('senza valore ufficiale');
  });
});
