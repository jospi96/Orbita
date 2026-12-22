import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { OrderManagementResponse } from '@core/api/generated/models';
import { OrderCompletion } from './order-completion';

const element = (fixture: ComponentFixture<unknown>) => fixture.nativeElement as HTMLElement;

function type(fixture: ComponentFixture<unknown>, label: string, value: string): void {
  const field = [...element(fixture).querySelectorAll('label')]
    .find((l) => l.textContent!.includes(label))!
    .querySelector('input')!;
  field.value = value;
  field.dispatchEvent(new Event('input'));
}

function press(fixture: ComponentFixture<unknown>, text: string): void {
  [...element(fixture).querySelectorAll('button')]
    .find((b) => b.textContent!.includes(text))!
    .click();
}

type Gap = NonNullable<OrderManagementResponse['gaps']>['missing'][number];

const management = (missing: Gap[], paid = true, paidAt: string | null = null) =>
  ({
    order: {
      id: 'o1',
      number: 'W-00001',
      currency: 'EUR',
      firstName: '',
      lastName: '',
      email: '',
      phone: null,
      paidAt,
      shipping: 0,
      lines: [
        {
          variantId: null,
          variantCode: 'SKU1',
          title: 'T-shirt',
          quantity: 2,
          unitPrice: 0,
          vatRate: 0,
        },
      ],
      marketplace: { code: 'MARKETPLACE_AMAZON', name: 'Amazon', orderId: 'A-1' },
    },
    gaps: { missing, paid, billable: false },
  }) as unknown as OrderManagementResponse;

describe('Dati mancanti di un ordine di un marketplace', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function open(data: OrderManagementResponse) {
    const fixture = TestBed.createComponent(OrderCompletion);
    fixture.componentRef.setInput('management', data);
    await fixture.whenStable();
    return fixture;
  }

  it('salva cliente, prezzi e prodotto abbinato', async () => {
    const fixture = await open(management(['CUSTOMER', 'ADDRESS', 'PRICES', 'PRODUCT']));
    expect(element(fixture).textContent).toContain('non va in fattura né nei corrispettivi');

    press(fixture, 'Abbina a un prodotto');
    await fixture.whenStable();
    press(fixture, 'Cerca');
    http
      .expectOne((r) => r.url.endsWith('/orders/articles'))
      .flush([
        { variantId: 'v1', code: 'TSHIRT', title: 'Maglietta', label: '', price: 20, vatRate: 22 },
      ]);
    await fixture.whenStable();
    press(fixture, 'TSHIRT');
    await fixture.whenStable();
    type(fixture, 'Cognome', 'Rossi');
    type(fixture, 'Indirizzo', 'Via Po 1');
    type(fixture, 'CAP', '10100');
    type(fixture, 'Città', 'Torino');
    type(fixture, 'Prezzo di un pezzo', '15.5');
    await fixture.whenStable();
    press(fixture, 'Salva i dati');

    const call = http.expectOne((r) => r.url.endsWith('/orders/o1/marketplace-data'));
    expect(call.request.body).toMatchObject({
      lastName: 'Rossi',
      address: { line: 'Via Po 1', postalCode: '10100', city: 'Torino', country: 'IT' },
      lines: [{ variantId: 'v1', title: 'Maglietta', unitPrice: 15.5, vatRate: null }],
      shipping: 0,
    });
    call.flush(management([]));
  });

  it('salva il solo cliente senza toccare gli importi', async () => {
    const fixture = await open(management(['CUSTOMER', 'PRICES']));
    type(fixture, 'Cognome', 'Rossi');
    await fixture.whenStable();
    press(fixture, 'Salva i dati');
    const call = http.expectOne((r) => r.url.endsWith('/marketplace-data'));
    expect(call.request.body.lines).toEqual([]);
    expect(call.request.body.address).toBeUndefined();
    call.flush(management(['PRICES']));
  });

  it('non chiede niente finche il canale aspetta il pagamento', async () => {
    const fixture = await open(management(['CUSTOMER', 'PRICES'], false));
    expect(element(fixture).textContent).toContain('possono ancora arrivare');
    expect(element(fixture).querySelector('form')).toBeNull();
  });

  it('riprova lo scarico della merce', async () => {
    const fixture = await open(management(['STOCK'], true, '2026-12-22T10:00:00Z'));
    expect(element(fixture).querySelector('form')).toBeNull();
    press(fixture, 'Riprova lo scarico');
    const call = http.expectOne((r) => r.url.endsWith('/marketplace-stock'));
    expect(call.request.body).toEqual({ unload: true });
    call.flush(management([]));
  });
});
