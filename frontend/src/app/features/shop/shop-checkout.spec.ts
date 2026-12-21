import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { CheckoutQuote, CheckoutResponse } from '@core/api/generated/models';
import { ShopCheckoutPage } from './shop-checkout';

const eur = (amount: number) => ({ amount, currency: 'EUR' });

function checkout(expiresAt: string): CheckoutResponse {
  return {
    expiresAt,
    shipments: 1,
    chargeSplitShipments: false,
    needsDelivery: true,
    countries: ['IT', 'SM'],
    anyCountry: false,
    pickupPoints: [
      { id: 'p1', name: 'Ritiro Milano', address: 'Via Roma 1', openingHours: null, fee: eur(0) },
    ],
    paymentMethods: [
      {
        code: 'PAYMENT_BANK_TRANSFER',
        name: 'Bonifico bancario',
        description: 'Bonifico',
        fee: eur(0),
        deliveryMethods: ['SHIPPING', 'PICKUP'],
      },
    ],
    cart: {
      token: 'cart-1',
      currency: 'EUR',
      language: 'it',
      expiresAt,
      itemCount: 2,
      lines: [],
      subtotal: eur(40),
    },
  };
}

const QUOTE: CheckoutQuote = {
  shippingOptions: [{ rateId: 'r1', name: 'Standard', price: eur(5.9) }],
  shippingRateId: 'r1',
  shipments: 1,
  extraShipmentsCharge: eur(0),
  subtotal: eur(40),
  discounts: [],
  discountTotal: eur(0),
  discountCode: null,
  discountError: null,
  shipping: eur(5.9),
  paymentFee: eur(0),
  total: eur(45.9),
  vatTotal: eur(8.28),
  vat: [],
};

describe('ShopCheckoutPage', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    localStorage.setItem('orbita.shop.cart', 'cart-1');
    await TestBed.configureTestingModule({
      imports: [ShopCheckoutPage],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('shows the reservation timer and the total, then places the order', async () => {
    const fixture = TestBed.createComponent(ShopCheckoutPage);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture.detectChanges();
    const expires = new Date(Date.now() + 10 * 60_000 + 30_000).toISOString();
    http.expectOne((r) => r.url.endsWith('/shop/carts/cart-1/checkout')).flush(checkout(expires));
    const quote = http.expectOne((r) => r.url.endsWith('/shop/carts/cart-1/checkout/quote'));
    expect(quote.request.body).toMatchObject({
      deliveryMethod: 'SHIPPING',
      country: 'IT',
      paymentMethod: 'PAYMENT_BANK_TRANSFER',
    });
    quote.flush(QUOTE);
    await fixture.whenStable();
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    expect(root.querySelector('[role="timer"]')?.textContent).toMatch(/10:(29|30)/);
    expect(root.querySelector('.summary .total')?.textContent).toContain('45,90');

    const page = fixture.componentInstance as unknown as {
      email: string;
      firstName: string;
      lastName: string;
      termsAccepted: boolean;
      address: { line: string; postalCode: string; city: string };
      place(): void;
    };
    page.email = 'anna@example.com';
    page.firstName = 'Anna';
    page.lastName = 'Rossi';
    page.termsAccepted = true;
    page.address.line = 'Via Verdi 3';
    page.address.postalCode = '20100';
    page.address.city = 'Milano';
    page.place();

    const order = http.expectOne((r) => r.url.endsWith('/shop/carts/cart-1/orders'));
    expect(order.request.body).toMatchObject({
      deliveryMethod: 'SHIPPING',
      shippingRateId: 'r1',
      paymentMethod: 'PAYMENT_BANK_TRANSFER',
      shippingAddress: { city: 'Milano', country: 'IT', province: null },
      termsAccepted: true,
    });
    order.flush({ token: 'order-1' });
    // Il carrello svuotato si rilegge (e segue lingua e valuta del negozio).
    const emptied = checkout(expires).cart;
    http
      .expectOne((r) => r.method === 'GET' && r.url.endsWith('/shop/carts/cart-1'))
      .flush(emptied);
    http
      .expectOne((r) => r.method === 'PUT' && r.url.endsWith('/shop/carts/cart-1'))
      .flush(emptied);
    expect(navigate).toHaveBeenCalledWith(['/shop', 'order', 'order-1']);
  });

  it('applies a discount code to the summary and to the order', async () => {
    const fixture = TestBed.createComponent(ShopCheckoutPage);
    fixture.detectChanges();
    const expires = new Date(Date.now() + 10 * 60_000).toISOString();
    http.expectOne((r) => r.url.endsWith('/checkout')).flush(checkout(expires));
    http.expectOne((r) => r.url.endsWith('/checkout/quote')).flush(QUOTE);
    const page = fixture.componentInstance as unknown as {
      discountInput: string;
      applyCode(): void;
      place(): void;
      email: string;
      termsAccepted: boolean;
    };
    page.discountInput = ' benvenuto ';
    page.applyCode();
    const quote = http.expectOne((r) => r.url.endsWith('/checkout/quote'));
    expect(quote.request.body).toMatchObject({ discountCode: 'benvenuto' });
    quote.flush({
      ...QUOTE,
      discounts: [{ label: 'Codice BENVENUTO', amount: eur(4) }],
      discountTotal: eur(4),
      discountCode: 'BENVENUTO',
      total: eur(41.9),
    });
    await fixture.whenStable();
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('.summary .discount')?.textContent).toContain('Codice BENVENUTO');
    expect(root.querySelector('.summary .total')?.textContent).toContain('41,90');

    page.place();
    const order = http.expectOne((r) => r.url.endsWith('/orders'));
    expect(order.request.body).toMatchObject({
      discountCode: 'BENVENUTO',
      returnUrl: `${location.origin}/shop/order/{token}`,
    });
  });

  it('offers a retry when the time is over', async () => {
    const fixture = TestBed.createComponent(ShopCheckoutPage);
    fixture.detectChanges();
    http
      .expectOne((r) => r.url.endsWith('/checkout'))
      .flush(checkout(new Date(Date.now() - 1000).toISOString()));
    http.expectOne((r) => r.url.endsWith('/checkout/quote')).flush(QUOTE);
    await fixture.whenStable();
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    expect(root.querySelector('[role="timer"]')?.textContent).toContain('Il tempo è scaduto');
    const submit = root.querySelector<HTMLButtonElement>('button[type="submit"]');
    expect(submit?.disabled).toBe(true);
  });
});
