import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { PublicOffer } from './public-offer';

const OFFER = {
  companyName: 'Consulenza Demo',
  number: 'O-00001',
  revision: 3,
  status: 'SENT',
  expired: false,
  clientName: 'Acme',
  contactName: 'Bruna Neri',
  title: 'Nuovo portale',
  startsOn: null,
  endsOn: null,
  validUntil: '2027-02-28',
  payment: '30 giorni fine mese',
  message: null,
  terms: null,
  lines: [
    {
      employeeName: 'Ada Rossi',
      description: 'Analisi',
      unit: 'DAY',
      rate: 400,
      quantity: 20,
      total: 8000,
    },
  ],
  total: 8000,
};

async function open(offer: object) {
  await TestBed.configureTestingModule({
    imports: [PublicOffer],
    providers: [provideHttpClient(), provideHttpClientTesting()],
  }).compileComponents();
  const fixture = TestBed.createComponent(PublicOffer);
  fixture.componentRef.setInput('token', 'segreto');
  await fixture.whenStable();
  const http = TestBed.inject(HttpTestingController);
  http.expectOne((r) => r.url.endsWith('/api/public/offers/segreto')).flush(offer);
  await fixture.whenStable();
  return { fixture, http, element: fixture.nativeElement as HTMLElement };
}

describe('PublicOffer', () => {
  it('accepts the version the client is reading', async () => {
    const { fixture, http, element } = await open(OFFER);
    expect(element.textContent).toContain('20 giornate');
    element.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    const request = http.expectOne((r) => r.url.endsWith('/segreto/answer'));
    expect(request.request.body).toEqual({
      revision: 3,
      accepted: true,
      name: 'Bruna Neri',
      reason: undefined,
    });
    request.flush({ ...OFFER, status: 'ACCEPTED' });
    await fixture.whenStable();
    expect(element.textContent).toContain('Offerta accettata');
    expect(element.querySelector('form')).toBeNull();
  });

  it('does not ask for an answer after the last valid day', async () => {
    const { element } = await open({ ...OFFER, expired: true });
    expect(element.textContent).toContain('scaduta');
    expect(element.querySelector('form')).toBeNull();
  });
});
