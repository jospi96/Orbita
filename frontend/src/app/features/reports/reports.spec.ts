import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { DashboardResponse, ReportTable } from '@core/api/generated/models';
import { niceTicks } from '@shared/components/charts/nice-scale';
import { presetPeriod } from './sections/period-filter';
import { DashboardSection } from './sections/dashboard-section';
import { SchedulesSection } from './sections/schedules-section';
import { TablesSection } from './sections/tables-section';

const DASHBOARD: DashboardResponse = {
  from: '2026-12-01',
  to: '2026-12-02',
  granularity: 'DAY',
  current: {
    sales: 150,
    orders: 3,
    pieces: 5,
    averageOrder: 50,
    margin: 60,
    marginPercent: 48.8,
  },
  previous: {
    sales: 100,
    orders: 0,
    pieces: 2,
    averageOrder: 50,
    margin: 40,
    marginPercent: 40,
  },
  series: [
    { start: '2026-12-01', label: '01/12/2026', sales: 100, orders: 1 },
    { start: '2026-12-02', label: '02/12/2026', sales: 50, orders: 2 },
  ],
  products: [{ label: 'Maglietta', sales: 150, pieces: 5 }],
  categories: [],
  brands: [],
  channels: [
    { label: 'Negozio online', sales: 100, pieces: 3 },
    { label: 'Preventivi', sales: 50, pieces: 2 },
  ],
  countries: [],
  stock: { value: 1200, lowStock: 2, staleProducts: 4, staleValue: 300, expiringLots: 0 },
};

const TABLE = {
  type: 'MARGIN_BY_ORDER',
  title: 'Margini per ordine',
  subtitle: 'Dal 01/12/2026 al 31/12/2026',
  columns: [
    { label: 'Ordine', kind: 'TEXT' },
    { label: 'Pagato il', kind: 'DATE' },
    { label: 'Margine', kind: 'MONEY' },
    { label: 'Margine %', kind: 'PERCENT' },
  ],
  rows: [
    ['W-00001', '2026-12-22', '1234.50', '39.0'],
    ['W-00002', '2026-12-22', null, null],
  ],
  totals: ['Totale', null, '1234.50', '39.0'],
  notes: ['Righe vendute senza un costo noto: 1.'],
} as unknown as ReportTable;

/** Gli spazi degli importi in italiano sono non separabili. */
const text = (fixture: ComponentFixture<unknown>) =>
  (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');

describe('Report', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sceglie tacche tonde che contengono il massimo', () => {
    expect(niceTicks(0)).toEqual([0, 1]);
    expect(niceTicks(87)).toEqual([0, 25, 50, 75, 100]);
    expect(niceTicks(1000)).toEqual([0, 250, 500, 750, 1000]);
  });

  it('calcola i periodi pronti con oggi compreso', () => {
    const today = new Date(2026, 11, 22);
    expect(presetPeriod('7', today)).toEqual({ from: '2026-12-16', to: '2026-12-22' });
    expect(presetPeriod('month', today)).toEqual({ from: '2026-12-01', to: '2026-12-22' });
    expect(presetPeriod('year', today)).toEqual({ from: '2026-01-01', to: '2026-12-22' });
  });

  it('confronta i totali con il periodo prima e apre la tabella dietro a un grafico', async () => {
    const fixture = TestBed.createComponent(DashboardSection);
    let opened: string | undefined;
    fixture.componentInstance.opened.subscribe((r) => (opened = r.type));
    fixture.detectChanges();
    http.expectOne((r) => r.url.endsWith('/reports/dashboard')).flush(DASHBOARD);
    await fixture.whenStable();

    expect(text(fixture)).toContain('+50%');
    // Prima non c'erano ordini: nessuna percentuale.
    expect(text(fixture)).toContain('Ordini3 prima: 0');
    const columns = fixture.nativeElement.querySelectorAll('.column') as NodeListOf<HTMLElement>;
    expect([...columns].map((c) => c.style.height)).toEqual(['100%', '50%']);

    const slot = fixture.nativeElement.querySelector('.slot') as HTMLElement;
    slot.dispatchEvent(new Event('focus'));
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('.tooltip').textContent).toContain('1 ordine');

    (fixture.nativeElement.querySelector('.stock button') as HTMLButtonElement).click();
    expect(opened).toBe('STOCK_VALUE');
  });

  it('mostra la tabella con importi e date in italiano', async () => {
    const fixture = TestBed.createComponent(TablesSection);
    fixture.componentRef.setInput('type', 'MARGIN_BY_ORDER');
    fixture.componentRef.setInput('period', { from: '2026-12-01', to: '2026-12-31' });
    fixture.detectChanges();
    const request = http.expectOne((r) => r.url.endsWith('/reports/tables/MARGIN_BY_ORDER'));
    expect(request.request.params.toString()).toBe('from=2026-12-01&to=2026-12-31');
    request.flush(TABLE);
    await fixture.whenStable();

    expect(text(fixture)).toContain('1.234,50 €');
    expect(text(fixture)).toContain('39,0%');
    expect(text(fixture)).toContain('22/12/26');
    expect(text(fixture)).toContain('senza un costo noto');
  });

  it('salva un invio con più destinatari', async () => {
    const fixture = TestBed.createComponent(SchedulesSection);
    fixture.detectChanges();
    http.expectOne((r) => r.url.endsWith('/reports/schedules')).flush([]);
    await fixture.whenStable();
    (fixture.nativeElement.querySelector('.btn--primary') as HTMLButtonElement).click();
    await fixture.whenStable();
    const input = fixture.nativeElement.querySelector('input[required]') as HTMLInputElement;
    input.value = 'a@example.com, b@example.com';
    input.dispatchEvent(new Event('input'));
    (fixture.nativeElement.querySelector('form') as HTMLFormElement).dispatchEvent(
      new Event('submit'),
    );

    const request = http.expectOne((r) => r.method === 'POST');
    expect(request.request.body).toEqual({
      type: 'SALES_BY_PERIOD',
      format: 'XLSX',
      frequency: 'WEEKLY',
      recipients: ['a@example.com', 'b@example.com'],
      enabled: true,
    });
    request.flush({});
    http.expectOne((r) => r.url.endsWith('/reports/schedules')).flush([]);
  });
});
