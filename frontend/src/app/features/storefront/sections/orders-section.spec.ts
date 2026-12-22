import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { OrdersSection } from './orders-section';

const summary = {
  id: 'o1',
  number: 'W-00001',
  placedAt: '2026-12-22T10:00:00Z',
  customerName: 'Anna Rossi',
  email: 'anna@example.com',
  total: 10,
  currency: 'EUR',
  channel: 'SHOP',
  status: 'PAID',
  paid: true,
};

describe('Lista e dettaglio degli ordini', () => {
  it('l’ordine si apre al posto della lista e poi si torna alla lista', async () => {
    vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'negozio', component: OrdersSection }]),
      ],
    });
    const http = TestBed.inject(HttpTestingController);
    const router = TestBed.inject(Router);
    const harness = await RouterTestingHarness.create('/negozio?marketplace=EBAY');
    const host = harness.routeNativeElement!;
    http
      .expectOne((r) => r.url.endsWith('/orders'))
      .flush({ items: [summary], total: 1, page: 0, size: 20 });
    http.expectOne((r) => r.url.endsWith('/marketplaces')).flush([]);
    await harness.fixture.whenStable();

    host.querySelector<HTMLElement>('tr.clickable')!.click();
    await harness.fixture.whenStable();
    expect(router.url).toBe('/negozio?marketplace=EBAY&ordine=o1');
    expect(host.querySelector('tr.clickable')).toBeNull();
    http
      .expectOne((r) => r.url.endsWith('/orders/o1/management'))
      .flush(null, { status: 404, statusText: '' });
    await harness.fixture.whenStable();

    // Il pulsante c'è anche se l'ordine non si carica.
    const back = [...host.querySelectorAll('button')].find((b) =>
      b.textContent!.includes('Torna alla lista'),
    )!;
    back.click();
    await harness.fixture.whenStable();
    expect(router.url).toBe('/negozio?marketplace=EBAY');
    expect(host.querySelector('tr.clickable')!.textContent).toContain('W-00001');
    http.verify();
  });
});
