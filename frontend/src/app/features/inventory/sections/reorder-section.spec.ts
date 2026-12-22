import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ReorderResponse, ReorderRow } from '@core/api/generated/models';
import { ReorderSection } from './reorder-section';

function row(code: string, supplierId: string | null, supplierName: string | null): ReorderRow {
  return {
    variantId: code,
    variantCode: code,
    title: code,
    label: '',
    supplierId,
    supplierName,
    supplierCode: null,
    purchasePrice: 5,
    leadTimeDays: 10,
    available: 1,
    incoming: 0,
    dailySales: 0.3,
    coverageDays: 3,
    reorderThreshold: null,
    suggested: 5,
  };
}

const REPORT: ReorderResponse = {
  periodDays: 30,
  safetyDays: 7,
  specialOrders: [
    {
      id: 'so1',
      reference: 'W-00001',
      code: null,
      description: 'Tavolo su misura',
      quantity: 2,
      unitCost: 60,
      status: 'OPEN',
      askedAt: '2027-02-01T10:00:00Z',
      orderedAt: null,
    },
  ],
  rows: [
    row('TAZZA', 's1', 'Ceramiche Rossi'),
    row('PIATTO', 's1', 'Ceramiche Rossi'),
    row('VASO', null, null),
  ],
};

describe('ReorderSection', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ReorderSection],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('groups the rows by supplier and creates an order for the chosen warehouse', async () => {
    const fixture = TestBed.createComponent(ReorderSection);
    let created: string | undefined;
    fixture.componentInstance.orderCreated.subscribe((id) => (created = id));
    http
      .expectOne((r) => r.url.endsWith('/inventory/warehouses'))
      .flush([
        { id: 'w1', name: 'Centrale', address: null, sellOnline: true, priority: 1, active: true },
      ]);
    http.expectOne((r) => r.url.endsWith('/inventory/reorder')).flush(REPORT);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;

    expect(Array.from(root.querySelectorAll('h2')).map((h) => h.textContent?.trim())).toEqual([
      'Articoli da ordinare per una vendita',
      'Ceramiche Rossi',
      'Senza fornitore',
    ]);
    [...root.querySelectorAll('button')]
      .find((b) => b.textContent?.includes('Segna ordinato'))!
      .click();
    const special = http.expectOne((r) => r.url.endsWith('/reorder/special-orders/so1'));
    expect(special.request.body).toEqual({ status: 'ORDERED' });
    special.flush({ ...REPORT.specialOrders[0], status: 'ORDERED' });
    const create = Array.from(root.querySelectorAll('button')).filter(
      (b) => b.textContent?.trim() === 'Crea ordine',
    );
    expect(create).toHaveLength(1);
    create[0].click();
    const request = http.expectOne((r) => r.url.endsWith('/purchase-orders/from-reorder'));
    expect(request.request.body).toEqual({ supplierId: 's1', warehouseId: 'w1' });
    request.flush({ id: 'po1' });
    expect(created).toBe('po1');
  });
});
