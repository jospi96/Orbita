import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { PublicQuoteResponse } from '@core/api/generated/models';
import { ShopQuotePage } from './shop-quote';

const euro = (amount: number) => ({ amount, currency: 'EUR' });

function quote(changes: Partial<PublicQuoteResponse>): PublicQuoteResponse {
  return {
    number: 'P-00001',
    revision: 3,
    status: 'SENT',
    expired: false,
    extensionAsked: false,
    validUntil: '2027-03-01',
    paymentMode: 'PAY_NOW',
    message: 'Come d’accordo',
    currency: 'EUR',
    email: 'anna@example.com',
    firstName: 'Anna',
    lastName: 'Rossi',
    phone: null,
    lines: [
      {
        code: null,
        title: 'Tavolo su misura',
        label: null,
        quantity: 2,
        listPrice: 100,
        discountPercent: 10,
        unitPrice: 90,
        lineTotal: 180,
        shipping: 15,
      },
    ],
    subtotal: 180,
    shipping: 15,
    total: 195,
    needsDelivery: true,
    countries: ['IT'],
    allCountries: false,
    pickupPoints: [
      { id: 'pp1', name: 'Sede', address: 'Via Roma 1', openingHours: null, fee: euro(0) },
    ],
    paymentMethods: [
      {
        code: 'PAYMENT_BANK_TRANSFER',
        name: 'Bonifico',
        description: '',
        fee: euro(0),
        deliveryMethods: ['SHIPPING', 'PICKUP', 'NONE'],
      },
    ],
    orderToken: null,
    ...changes,
  };
}

const totals = (total: number) => ({
  shippingOptions: [],
  shippingRateId: null,
  shipments: 1,
  extraShipmentsCharge: euro(0),
  subtotal: euro(180),
  discounts: [],
  discountTotal: euro(0),
  discountCode: null,
  discountError: null,
  shipping: euro(total - 180),
  paymentFee: euro(0),
  total: euro(total),
  vatTotal: euro(20),
  vat: [],
});

describe('ShopQuotePage', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ShopQuotePage],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  async function open(data: PublicQuoteResponse): Promise<ComponentFixture<ShopQuotePage>> {
    const fixture = TestBed.createComponent(ShopQuotePage);
    fixture.componentRef.setInput('token', 'tok-1');
    fixture.detectChanges();
    http.expectOne((r) => r.method === 'GET' && r.url.endsWith('/shop/quotes/tok-1')).flush(data);
    await fixture.whenStable();
    return fixture;
  }

  const summary = () => http.expectOne((r) => r.url.endsWith('/shop/quotes/tok-1/summary'));

  function button(root: HTMLElement, text: string): HTMLButtonElement | undefined {
    return [...root.querySelectorAll('button')].find((b) => b.textContent?.includes(text));
  }

  it('buys the version of the quote the customer is looking at', async () => {
    const fixture = await open(quote({}));
    summary().flush(totals(195));
    await fixture.whenStable();
    const root: HTMLElement = fixture.nativeElement;
    expect(root.textContent).toContain('Tavolo su misura');
    expect(root.querySelector('.summary .total')?.textContent).toContain('195,00');

    [...root.querySelectorAll('label')]
      .find((l) => l.textContent?.includes('Ritiro da'))!
      .querySelector('input')!
      .click();
    const pickup = summary();
    expect(pickup.request.body).toMatchObject({ deliveryMethod: 'PICKUP', pickupPointId: 'pp1' });
    pickup.flush(totals(180));
    root.querySelector<HTMLInputElement>('input[name="terms"]')!.click();
    await fixture.whenStable();

    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    button(root, 'Acquista')!.click();
    const order = http.expectOne((r) => r.url.endsWith('/shop/quotes/tok-1/orders'));
    expect(order.request.body).toMatchObject({
      revision: 3,
      order: { email: 'anna@example.com', deliveryMethod: 'PICKUP', termsAccepted: true },
    });
    order.flush({ token: 'ord-1', paymentAction: {} });
    expect(navigate).toHaveBeenCalledWith(['/shop', 'order', 'ord-1']);
  });

  it('lets the customer ask for more time once the quote has expired', async () => {
    const fixture = await open(quote({ expired: true }));
    const root: HTMLElement = fixture.nativeElement;
    expect(root.textContent).toContain('è scaduto');
    expect(button(root, 'Acquista')).toBeUndefined();

    button(root, 'Chiedi una proroga')!.click();
    http
      .expectOne((r) => r.url.endsWith('/shop/quotes/tok-1/extension'))
      .flush(quote({ expired: true, extensionAsked: true }));
    await fixture.whenStable();
    expect(root.textContent).toContain('Abbiamo ricevuto la tua richiesta di proroga');
  });

  it('is accepted first and paid later when the company wants so', async () => {
    const fixture = await open(quote({ paymentMode: 'ACCEPT_FIRST' }));
    const root: HTMLElement = fixture.nativeElement;
    expect(button(root, 'Acquista')).toBeUndefined();

    button(root, 'Accetta il preventivo')!.click();
    const accept = http.expectOne((r) => r.url.endsWith('/shop/quotes/tok-1/accept'));
    expect(accept.request.body).toEqual({ revision: 3 });
    accept.flush(quote({ paymentMode: 'ACCEPT_FIRST', status: 'ACCEPTED' }));
    summary().flush(totals(195));
    await fixture.whenStable();
    expect(button(root, 'Acquista')).toBeDefined();
  });
});
