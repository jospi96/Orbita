import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { ShopSearch } from './shop-search';

const product = (code: string, title: string, image?: string) => ({
  id: code,
  code,
  title,
  slug: code.toLowerCase(),
  brand: null,
  images: image ? [{ url: image, variantId: null, alt: null }] : [],
  priceFrom: { amount: 12.9, currency: 'EUR' },
  variants: [],
});

describe('Suggerimenti nella ricerca del negozio', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<ShopSearch>;
  let host: HTMLElement;
  let input: HTMLInputElement;

  const type = (value: string) => {
    input.value = value;
    input.dispatchEvent(new Event('input'));
  };
  const key = (name: string) => {
    const event = new KeyboardEvent('keydown', { key: name, cancelable: true });
    input.dispatchEvent(event);
    fixture.detectChanges();
    return event;
  };
  const answer = (q: string, items: unknown[], total = items.length) => {
    vi.advanceTimersByTime(300);
    http
      .expectOne((r) => r.url === '/api/v1/shop/products' && r.params.get('q') === q)
      .flush({ items, total, page: 0, size: 6, currency: 'EUR' });
    fixture.detectChanges();
  };
  const options = () => [...host.querySelectorAll<HTMLElement>('[role=option]')];
  const isOpen = () => input.getAttribute('aria-expanded') === 'true';

  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ShopSearch);
    fixture.detectChanges();
    host = fixture.nativeElement as HTMLElement;
    input = host.querySelector('input')!;
  });

  afterEach(() => {
    http.verify();
    vi.useRealTimers();
  });

  it('dopo una pausa propone i prodotti con foto, prezzo e testo evidenziato', () => {
    type('m');
    vi.advanceTimersByTime(300);
    type('ma');
    vi.advanceTimersByTime(100);
    type('mag');
    answer('mag', [product('A', 'La Maglietta', '/foto.png'), product('B', 'Magnete')], 9);
    expect(isOpen()).toBe(true);
    expect(options()[0].querySelector('img')!.getAttribute('src')).toBe('/foto.png');
    expect(options()[0].querySelector('mark')!.textContent).toBe('Mag');
    expect(options()[0].textContent).toContain('12,90');
    expect(options()[1].querySelector('img')).toBeNull();
    expect(options()[1].querySelector('.placeholder')).not.toBeNull();
    expect(options()[2].textContent).toContain('Vedi tutti i 9 risultati');
  });

  it('una lettera in più annulla la richiesta già partita', () => {
    type('ma');
    vi.advanceTimersByTime(300);
    const old = http.expectOne((r) => r.params.get('q') === 'ma');
    type('mag');
    expect(old.cancelled).toBe(true);
    answer('mag', []);
    expect(host.textContent).toContain('Nessun prodotto trovato.');
  });

  it('con frecce e Invio si apre il prodotto, con Esc si chiude', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    type('mag');
    answer('mag', [product('A', 'Maglietta'), product('B', 'Magnete')]);
    key('ArrowDown');
    key('ArrowDown');
    expect(input.getAttribute('aria-activedescendant')).toBe(options()[1].id);
    expect(key('Enter').defaultPrevented).toBe(true);
    expect(navigate).toHaveBeenCalledWith(['/shop', 'p', 'B', 'b']);
    expect(isOpen()).toBe(false);

    type('mag');
    answer('mag', [product('A', 'Maglietta')]);
    key('Escape');
    expect(isOpen()).toBe(false);
  });

  it('Invio senza una scelta apre tutti i risultati, anche se i suggerimenti falliscono', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    type('mag');
    vi.advanceTimersByTime(300);
    http
      .expectOne((r) => r.params.get('q') === 'mag')
      .flush(null, { status: 500, statusText: 'Errore' });
    fixture.detectChanges();
    expect(isOpen()).toBe(false);
    host.querySelector('form')!.dispatchEvent(new Event('submit'));
    expect(navigate).toHaveBeenCalledWith(['/shop', 'search'], { queryParams: { q: 'mag' } });
  });
});
