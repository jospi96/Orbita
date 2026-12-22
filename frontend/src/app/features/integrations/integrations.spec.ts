import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ChannelResponse } from '@core/api/generated/models';
import { ApiKeysSection } from './sections/api-keys-section';
import { MarketplaceSection } from './sections/marketplace-section';
import { WebhooksSection } from './sections/webhooks-section';

const element = (fixture: ComponentFixture<unknown>) => fixture.nativeElement as HTMLElement;

const button = (fixture: ComponentFixture<unknown>, label: string) =>
  [...element(fixture).querySelectorAll('button')].find((b) => b.textContent!.includes(label))!;

const input = (fixture: ComponentFixture<unknown>, name: string) =>
  element(fixture).querySelector<HTMLInputElement>(`input[name="${name}"]`)!;

const labelled = (fixture: ComponentFixture<unknown>, label: string) =>
  [...element(fixture).querySelectorAll('label')]
    .find((l) => l.textContent!.includes(label))!
    .querySelector('input')!;

function type(field: HTMLInputElement, value: string): void {
  field.value = value;
  field.dispatchEvent(new Event('input'));
}

const EBAY = {
  code: 'MARKETPLACE_EBAY',
  name: 'eBay',
  description: 'Annunci',
  kind: 'LISTINGS',
  enabled: true,
  published: 3,
  errors: 1,
  ordersToComplete: 0,
  lastError: 'Un articolo è stato rifiutato',
  syncRequested: false,
  lastSyncAt: '2026-12-22T10:00:00Z',
  feedUrl: null,
  feedReadAt: null,
} as ChannelResponse;

describe('Integrazioni', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  const settings = (apiEnabled: boolean, webhooksEnabled: boolean) =>
    http
      .expectOne((r) => r.method === 'GET' && r.url.endsWith('/integrations/settings'))
      .flush({ apiEnabled, webhooksEnabled });

  it('mostra il segreto di una chiave solo quando si crea', async () => {
    const fixture = TestBed.createComponent(ApiKeysSection);
    fixture.detectChanges();
    settings(true, false);
    http.expectOne('/api/v1/integrations/api-keys').flush([]);
    fixture.detectChanges();
    button(fixture, 'Nuova chiave').click();
    fixture.detectChanges();
    await fixture.whenStable();
    type(input(fixture, 'name'), 'Gestionale');
    fixture.detectChanges();
    expect(button(fixture, 'Crea la chiave').disabled).toBe(true);
    labelled(fixture, 'Leggere le giacenze').click();
    fixture.detectChanges();
    button(fixture, 'Crea la chiave').click();
    const request = http.expectOne('/api/v1/integrations/api-keys');
    expect(request.request.body).toMatchObject({ name: 'Gestionale', scopes: ['STOCK_READ'] });
    const key = {
      id: 'k1',
      name: 'Gestionale',
      prefix: 'orb_abc',
      scopes: ['STOCK_READ'],
      active: true,
    };
    request.flush({ key, secret: 'orb_abcdef' });
    http.expectOne('/api/v1/integrations/api-keys').flush([key]);
    fixture.detectChanges();
    expect(element(fixture).textContent).toContain('orb_abcdef');
    button(fixture, 'Ho finito').click();
    fixture.detectChanges();
    expect(element(fixture).textContent).not.toContain('orb_abcdef');
  });

  it('accende i webhook senza spegnere l’API e mostra perché una consegna non riesce', () => {
    const fixture = TestBed.createComponent(WebhooksSection);
    fixture.detectChanges();
    settings(true, false);
    http
      .expectOne('/api/v1/integrations/webhooks')
      .flush([{ id: 'w1', url: 'https://erp.example/', events: ['ORDER_PAID'], active: true }]);
    fixture.detectChanges();
    button(fixture, 'Accendi').click();
    const update = http.expectOne('/api/v1/integrations/settings');
    expect(update.request.body).toEqual({ apiEnabled: true, webhooksEnabled: true });
    update.flush({ apiEnabled: true, webhooksEnabled: true });
    button(fixture, 'Consegne').click();
    http.expectOne('/api/v1/integrations/webhooks/w1/deliveries').flush({
      items: [
        {
          id: 'd1',
          event: 'ORDER_PAID',
          body: '{"type":"order.paid"}',
          status: 'FAILED',
          attempts: 7,
          error: 'Il server ha risposto 503',
          createdAt: '2026-12-22T10:00:00Z',
        },
      ],
      total: 1,
      page: 0,
      size: 20,
    });
    fixture.detectChanges();
    expect(element(fixture).textContent).toContain('Il server ha risposto 503');
    expect(element(fixture).textContent).toContain('"type": "order.paid"');
  });

  it('sceglie cosa pubblicare su un canale', async () => {
    const fixture = TestBed.createComponent(MarketplaceSection);
    fixture.detectChanges();
    http.expectOne('/api/v1/marketplace/channels').flush([EBAY]);
    http.expectOne('/api/v1/marketplace/storefronts').flush([{ id: 's1', name: 'Negozio' }]);
    fixture.detectChanges();
    expect(button(fixture, 'Allinea adesso')).toBeUndefined();
    button(fixture, 'Prodotti da pubblicare').click();
    fixture.detectChanges();
    http
      .expectOne((r) => r.url.endsWith('/marketplace/categories'))
      .flush([{ id: 'c1', name: 'Abiti', parentId: null, slug: 'abiti', sortOrder: 0 }]);
    fixture.detectChanges();
    await fixture.whenStable();
    type(input(fixture, 'buffer'), '2');
    type(labelled(fixture, 'Abiti'), ' 15687 ');
    fixture.detectChanges();
    button(fixture, 'Salva').click();
    const request = http.expectOne('/api/v1/marketplace/channels/MARKETPLACE_EBAY');
    expect(request.request.body).toEqual({
      storefrontId: 's1',
      allProducts: true,
      productIds: [],
      stockBuffer: 2,
      categories: { c1: '15687' },
    });
    const setup = request.request.body;
    request.flush({ ...EBAY, setup });
    http.expectOne('/api/v1/marketplace/channels').flush([{ ...EBAY, setup }]);
    fixture.detectChanges();
    expect(element(fixture).textContent).toContain('1 rifiutato');
    expect(button(fixture, 'Allinea adesso')).toBeDefined();
  });
});
