import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SHOP_TEXTS_EN } from './shop-texts';
import { ShopState } from './shop.state';

describe('Testi del negozio', () => {
  let shop: ShopState;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    shop = TestBed.inject(ShopState);
  });

  it('usa l’italiano di suo e l’inglese per le altre lingue, con i valori al loro posto', () => {
    expect(shop.t('Ordine {0}', 'W-7')).toBe('Ordine W-7');
    shop.language.set('en');
    expect(shop.t('Ordine {0}', 'W-7')).toBe('Order W-7');
    shop.language.set('de');
    expect(shop.t('Iscriviti')).toBe('Subscribe');
  });

  it('non perde nessun valore nelle traduzioni', () => {
    const holes = (text: string) => (text.match(/\{\d\}/g) ?? []).sort();
    for (const [italian, english] of Object.entries(SHOP_TEXTS_EN)) {
      expect(holes(english), italian).toEqual(holes(italian));
    }
  });

  it('traduce gli errori noti e i metodi di pagamento', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: { code: 'SHOP_INSUFFICIENT_STOCK', detail: 'Merce insufficiente' },
    });
    expect(shop.problem(error)).toBe('Merce insufficiente');
    shop.language.set('en');
    expect(shop.problem(error)).toBe('There are not enough items in stock.');
    expect(shop.paymentName('PAYMENT_BANK_TRANSFER', 'Bonifico bancario')).toBe('Bank transfer');
  });

  it('scrive sempre il punto delle migliaia', () => {
    const text = shop.format({ amount: 1486.14, currency: 'EUR' }).replace(/\s/g, ' ');
    expect(text).toBe('1.486,14 €');
  });
});
