import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { QuoteEditor } from './quote-editor';
import { lineTotal, unitPrice } from './quote-lines';

const storefront = {
  id: 's1',
  name: 'Negozio',
  active: true,
  languages: ['it'],
  currencies: ['EUR'],
  defaultLanguage: 'it',
  defaultCurrency: 'EUR',
};

describe('QuoteEditor', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [QuoteEditor],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function write(
    fixture: ComponentFixture<QuoteEditor>,
    label: string,
    value: string,
  ): Promise<void> {
    const field = [...(fixture.nativeElement as HTMLElement).querySelectorAll('label')]
      .filter((l) => l.textContent?.trim().startsWith(label))
      .at(-1)!
      .querySelector('input')!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  it('writes a quote with a catalog article and a free line, then sends it', async () => {
    const fixture = TestBed.createComponent(QuoteEditor);
    fixture.componentRef.setInput('quoteId', null);
    fixture.componentRef.setInput('defaults', { validDays: 10, paymentMode: 'ACCEPT_FIRST' });
    fixture.detectChanges();
    http.expectOne((r) => r.url.endsWith('/shop-admin/storefronts')).flush([storefront]);
    await fixture.whenStable();
    const root: HTMLElement = fixture.nativeElement;
    const button = (text: string) =>
      [...root.querySelectorAll('button')].find((b) => b.textContent?.includes(text))!;

    await write(fixture, 'Nome', 'Anna');
    await write(fixture, 'Cognome', 'Rossi');
    await write(fixture, 'Email', 'anna@example.com');
    button('Cerca').click();
    http
      .expectOne((r) => r.url.endsWith('/shop-admin/quotes/articles'))
      .flush([
        {
          variantId: 'v1',
          code: 'TSHIRT',
          title: 'Maglietta',
          label: '',
          price: 20,
          vatRate: 22,
          physical: true,
          available: 5,
          averageCost: 8,
        },
      ]);
    await fixture.whenStable();
    button('Aggiungi').click();
    await fixture.whenStable();
    await write(fixture, 'Sconto', '10');
    await write(fixture, 'Spedizione', '4');
    button('Riga libera').click();
    await fixture.whenStable();
    await write(fixture, 'Riga libera', 'Tavolo su misura');
    await write(fixture, 'Prezzo', '100');
    expect(root.querySelector('.totals')?.textContent).toContain('122,00');

    button('Salva e manda al cliente').click();
    const create = http.expectOne(
      (r) => r.method === 'POST' && r.url.endsWith('/shop-admin/quotes'),
    );
    expect(create.request.body).toMatchObject({
      storefrontId: 's1',
      paymentMode: 'ACCEPT_FIRST',
      lines: [
        { variantId: 'v1', discountPercent: 10, shipping: 4, toOrder: false },
        { title: 'Tavolo su misura', listPrice: 100, vatRate: 22, toOrder: true },
      ],
    });
    const saved = {
      ...create.request.body,
      id: 'q1',
      number: 'P-00001',
      token: 'tok',
      status: 'DRAFT',
      expired: false,
    };
    create.flush(saved);
    http
      .expectOne((r) => r.url.endsWith('/shop-admin/quotes/q1/send'))
      .flush({
        ...saved,
        status: 'SENT',
        sentAt: '2027-02-01T10:00:00Z',
        url: 'https://negozio.example/shop/quote/tok',
      });
    await fixture.whenStable();
    expect(root.textContent).toContain('Preventivo mandato a anna@example.com');
  });

  it('rounds the discounted price to the cent, like the server', () => {
    const line = {
      variantId: null,
      code: '',
      title: 'Prova',
      label: '',
      quantity: 3,
      listPrice: 9.99,
      discountPercent: 15,
      shipping: 0,
      vatRate: 22,
      physical: true,
      toOrder: true,
      unitCost: null,
    };
    expect(unitPrice(line)).toBe(8.49);
    expect(lineTotal(line)).toBeCloseTo(25.47, 2);
  });
});
