import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  CampaignResponse,
  CartReminderPageResponse,
  StorefrontResponse,
} from '@core/api/generated/models';
import { CampaignsSection } from './sections/campaigns-section';
import { CartRemindersSection } from './sections/cart-reminders-section';

const STOREFRONTS = [
  { id: 's1', name: 'Negozio', languages: ['it', 'en'] },
] as StorefrontResponse[];

const DRAFT = {
  id: 'c1',
  storefrontId: 's1',
  subject: 'Novità',
  body: 'Ciao',
  language: null,
  productIds: [],
  status: 'DRAFT',
  audience: 2,
  recipients: 0,
  delivered: 0,
  failed: 0,
  createdAt: '2026-12-22T10:00:00Z',
} as unknown as CampaignResponse;

/** Gli spazi degli importi in italiano sono non separabili. */
const text = (fixture: ComponentFixture<unknown>) =>
  (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');

const button = (fixture: ComponentFixture<unknown>, label: string) =>
  [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].find((b) =>
    b.textContent!.includes(label),
  )!;

describe('Marketing', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    // jsdom non ha le finestre modali.
    HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
      this.open = true;
    };
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function campaigns(list: CampaignResponse[]): ComponentFixture<CampaignsSection> {
    const fixture = TestBed.createComponent(CampaignsSection);
    fixture.componentRef.setInput('storefronts', STOREFRONTS);
    fixture.detectChanges();
    http.expectOne('/api/v1/marketing/campaigns').flush(list);
    fixture.detectChanges();
    return fixture;
  }

  it('manda una bozza subito dopo aver mostrato a quanti iscritti va', () => {
    const fixture = campaigns([DRAFT]);
    button(fixture, 'Invia…').click();
    fixture.detectChanges();
    expect(text(fixture)).toContain('andrà a 2 iscritti');
    button(fixture, 'Invia adesso').click();
    const request = http.expectOne('/api/v1/marketing/campaigns/c1/schedule');
    expect(request.request.body).toEqual({});
    request.flush({ ...DRAFT, status: 'SCHEDULED' });
    http
      .expectOne('/api/v1/marketing/campaigns')
      .flush([{ ...DRAFT, status: 'SENDING', startedAt: '2026-12-22T10:01:00Z', recipients: 2 }]);
    fixture.detectChanges();
    expect(text(fixture)).toContain('La newsletter è in partenza.');
    expect(text(fixture)).toContain('In invio');
    expect(button(fixture, 'Ferma')).toBeDefined();
    expect(button(fixture, 'Elimina')).toBeUndefined();
  });

  it('mostra l’anteprima in un riquadro che non esegue script', () => {
    const fixture = campaigns([DRAFT]);
    button(fixture, 'Anteprima').click();
    http
      .expectOne('/api/v1/marketing/campaigns/preview')
      .flush({ subject: 'Novità', html: '<p>Ciao</p>' });
    fixture.detectChanges();
    const frame = (fixture.nativeElement as HTMLElement).querySelector('iframe')!;
    expect(frame.getAttribute('sandbox')).toBe('');
    expect(frame.srcdoc).toContain('<p>Ciao</p>');
  });

  it('avvisa se i promemoria sono spenti e riassume gli ordini recuperati', () => {
    const fixture = TestBed.createComponent(CartRemindersSection);
    fixture.detectChanges();
    http
      .expectOne((r) => r.url.endsWith('/cart-reminders'))
      .flush({
        items: [],
        total: 0,
        page: 0,
        size: 20,
        lastMonth: { reminders: 6, carts: 4, orders: 1, revenue: 40 },
      } satisfies CartReminderPageResponse);
    http.expectOne('/api/v1/marketing/settings').flush({ cartRecoveryEnabled: false });
    fixture.detectChanges();
    expect(text(fixture)).toContain('I promemoria sono spenti');
    expect(text(fixture)).toContain('25% dei carrelli');
    expect(text(fixture)).toContain('40,00 €');
  });
});
