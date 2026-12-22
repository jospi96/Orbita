import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal, Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ShopHome } from './shop-home';
import { ShopList } from './shop-list';
import { ShopState } from './shop.state';

describe('Prodotti del negozio durante il caricamento', () => {
  it.each<[string, Type<unknown>, string]>([
    ['vetrina', ShopHome, 'Nessun prodotto in vendita al momento.'],
    ['elenco', ShopList, 'Nessun prodotto trovato.'],
  ])('%s: dice che è vuota solo dopo la risposta', async (_name, page, message) => {
    const storefront = signal({
      name: 'Negozio',
      language: 'it',
      currency: 'EUR',
      categories: [],
      testimonials: [],
    });
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: ShopState,
          useValue: {
            base: '/shop',
            storefront,
            language: () => 'it',
            currency: () => 'EUR',
            t: (text: string) => text,
            problem: () => '',
          },
        },
      ],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(page);
    const host = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    const request = http.expectOne((r) => r.url === '/api/v1/shop/products');
    expect(host.textContent).not.toContain(message);

    request.flush({ items: [], total: 0, page: 0, size: 8 });
    fixture.detectChanges();
    expect(host.textContent).toContain(message);
    fixture.destroy();
  });
});
