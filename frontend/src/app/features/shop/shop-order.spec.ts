import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { OrderResponse } from '@core/api/generated/models';
import { loadPaymentAction, savePaymentAction } from './online-payment';
import { ShopOrderPage } from './shop-order';

function order(status: OrderResponse['status']): OrderResponse {
  return {
    id: 'o1',
    number: 'W-00001',
    token: 'tok-1',
    status,
    placedAt: '2027-03-01T10:00:00Z',
    currency: 'EUR',
    email: 'anna@example.com',
    firstName: 'Anna',
    lastName: 'Rossi',
    phone: null,
    note: null,
    deliveryMethod: 'SHIPPING',
    shippingRateName: 'Standard',
    pickupPointName: null,
    pickupPointAddress: null,
    shipments: 1,
    paymentMethod: 'PAYMENT_PAYPAL',
    paymentMethodName: 'PayPal',
    paymentDueAt: '2027-03-01T10:30:00Z',
    paidAt: null,
    cancellableUntil: null,
    cancelledAt: null,
    paymentInfo: {},
    lines: [],
    subtotal: 40,
    shipping: 5.9,
    paymentFee: 0,
    total: 41.9,
    vatTotal: 7.56,
    discountCode: 'BENVENUTO',
    discountTotal: 4,
    statusName: null,
    shippedAt: null,
    readyAt: null,
    deliveredAt: null,
    refundedTotal: 0,
    parcels: [],
    paymentAction: {},
  };
}

describe('ShopOrderPage', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ShopOrderPage],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  async function open(): Promise<ComponentFixture<ShopOrderPage>> {
    const fixture = TestBed.createComponent(ShopOrderPage);
    fixture.componentRef.setInput('token', 'tok-1');
    fixture.detectChanges();
    await fixture.whenStable();
    http
      .expectOne((r) => r.method === 'GET' && r.url.endsWith('/shop/orders/tok-1'))
      .flush(order('PENDING_PAYMENT'));
    return fixture;
  }

  it('asks the provider how the payment went when the customer comes back', async () => {
    savePaymentAction('tok-1', { provider: 'paypal', redirectUrl: 'https://paypal.test/a' });
    const fixture = await open();
    const confirm = http.expectOne((r) => r.url.endsWith('/shop/orders/tok-1/payment/confirm'));
    expect(confirm.request.method).toBe('POST');
    confirm.flush(order('PAID'));
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    expect(root.textContent).toContain('Abbiamo ricevuto il pagamento');
    expect(root.textContent).toContain('Sconti (codice BENVENUTO)');
    expect(loadPaymentAction('tok-1')).toBeNull();
  });

  it('offers PayPal again while the payment is still pending', async () => {
    savePaymentAction('tok-1', { provider: 'paypal', redirectUrl: 'https://paypal.test/a' });
    const fixture = await open();
    http.expectOne((r) => r.url.endsWith('/payment/confirm')).flush(order('PENDING_PAYMENT'));
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    const link = root.querySelector<HTMLAnchorElement>('a.btn--primary');
    expect(link?.href).toBe('https://paypal.test/a');
    expect(root.textContent).toContain('non risulta ancora completato');
  });

  it('shows the parcels and lets the customer ask for a return', async () => {
    const fixture = TestBed.createComponent(ShopOrderPage);
    fixture.componentRef.setInput('token', 'tok-1');
    fixture.detectChanges();
    http
      .expectOne((r) => r.method === 'GET' && r.url.endsWith('/shop/orders/tok-1'))
      .flush({
        ...order('SHIPPED'),
        statusName: 'Affidato al corriere',
        parcels: [
          {
            carrier: 'BRT',
            trackingNumber: 'T1',
            trackingUrl: 'https://brt.example/T1',
            shippedAt: '2027-03-02T10:00:00Z',
          },
        ],
      });
    fixture.detectChanges();
    const options = {
      allowed: true,
      until: null,
      instructions: null,
      lines: [{ orderLine: 0, title: 'Maglietta', label: null, quantity: 2 }],
      returns: [],
    };
    http.expectOne((r) => r.url.endsWith('/shop/orders/tok-1/returns')).flush(options);
    http
      .expectOne((r) => r.url.endsWith('/shop/orders/tok-1/reviews'))
      .flush({ open: false, moderated: true, author: '', items: [] });
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.textContent).toContain('Affidato al corriere');
    expect(el.querySelector('a[href="https://brt.example/T1"]')).not.toBeNull();

    const button = (text: string) =>
      [...el.querySelectorAll('button')].find((b) => b.textContent?.includes(text))!;
    button('Chiedi un reso').click();
    await fixture.whenStable();
    const quantity = el.querySelector<HTMLInputElement>('input[type="number"]')!;
    quantity.value = '1';
    quantity.dispatchEvent(new Event('input'));
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
    const request = http.expectOne(
      (r) => r.method === 'POST' && r.url.endsWith('/shop/orders/tok-1/returns'),
    );
    expect(request.request.body.lines).toEqual([{ orderLine: 0, quantity: 1 }]);
    request.flush({ ...options, allowed: false, lines: [] });
  });

  it('cancels the order after a confirmation in the page', async () => {
    const fixture = await open();
    const until = '2027-03-01T11:00:00Z';
    http
      .expectOne((r) => r.url.endsWith('/payment/confirm') || r.method === 'POST')
      .flush({ ...order('PROCESSING'), cancellableUntil: until });
    await fixture.whenStable();
    const page = fixture.nativeElement as HTMLElement;
    const click = async (text: string) => {
      const button = Array.from(page.querySelectorAll('button')).find(
        (b) => b.textContent?.trim() === text,
      );
      button!.click();
      await fixture.whenStable();
    };

    await click('Annulla ordine');
    http.expectNone((r) => r.url.endsWith('/cancel'));
    await click("Sì, annulla l'ordine");
    http.expectOne((r) => r.url.endsWith('/orders/tok-1/cancel')).flush(order('CANCELLED'));
    await fixture.whenStable();
    expect(page.querySelector('.status')?.textContent).toContain('Annullato');
    expect(page.querySelector('app-shop-order-cancel')).toBeNull();
  });
});
