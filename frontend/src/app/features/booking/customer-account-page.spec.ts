import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { CustomerIdentity, MyAppointmentResponse } from '@core/api/generated/models';
import { CustomerAccountPage } from './customer-account-page';

const ACCOUNT: CustomerIdentity = {
  id: 'c1',
  email: 'giulia@example.com',
  firstName: 'Giulia',
  lastName: 'Rossi',
  phone: null,
  emailVerified: true,
  hasPassword: true,
};
const TOMORROW = new Date(Date.now() + 86_400_000).toISOString();
const APPOINTMENT: MyAppointmentResponse = {
  id: 'a1',
  startsAt: TOMORROW,
  endsAt: TOMORROW,
  timeZone: 'Europe/Rome',
  locationName: 'Centro',
  operatorName: 'Anna',
  services: ['Piega'],
  status: 'CONFIRMED',
  cancellableUntil: TOMORROW,
};

describe('CustomerAccountPage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<CustomerAccountPage>;
  const page = () => fixture.nativeElement as HTMLElement;
  const click = async (text: string) => {
    const buttons = Array.from(page().querySelectorAll('button'));
    buttons.find((b) => b.textContent?.trim() === text)!.click();
    await fixture.whenStable();
  };
  const write = async (selector: string, value: string) => {
    const field = page().querySelector<HTMLInputElement>(selector)!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  };
  const answer = async (path: string, body: object) => {
    http.expectOne((r) => r.url.endsWith(path)).flush(body);
    await fixture.whenStable();
  };

  async function open(): Promise<void> {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { queryParamMap: convertToParamMap({ salone: 's1' }) } },
        },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CustomerAccountPage);
    await fixture.whenStable();
  }

  beforeEach(() => localStorage.clear());
  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('dopo l’accesso mostra gli appuntamenti e li disdice', async () => {
    await open();
    await write('input[name=email]', 'giulia@example.com');
    await write('input[name=password]', 'password-lunga');
    await click('Accedi');
    await answer('/customer-area/account/login', { token: 's', expiresAt: '', account: ACCOUNT });
    await answer('/customer-area/appointments', [APPOINTMENT]);
    await answer('/customer-area/orders', []);
    await answer('/customer-area/support', []);
    expect(page().textContent).toContain('con Anna · Centro');
    expect(localStorage.getItem('orbita.shop.account')).toBe('s');

    await click('Disdici');
    await click('Sì, disdici');
    await answer('/appointments/a1/cancel', {
      ...APPOINTMENT,
      status: 'CANCELLED',
      cancellableUntil: null,
    });
    expect(page().querySelector('app-customer-appointments .badge')?.textContent).toBe('Disdetto');
  });

  it('apre una richiesta di assistenza su un appuntamento', async () => {
    localStorage.setItem('orbita.shop.account', 's');
    await open();
    await answer('/customer-area/account', ACCOUNT);
    await answer('/customer-area/appointments', [APPOINTMENT]);
    await answer('/customer-area/orders', []);
    await answer('/customer-area/support', []);

    await click('Chiedi assistenza');
    const about = page().querySelector<HTMLSelectElement>('select[name=reference]')!;
    about.value = 'a1';
    about.dispatchEvent(new Event('change'));
    await write('input[name=subject]', 'Colore');
    await write('textarea[name=message]', 'Posso cambiare?');
    await click('Invia la richiesta');
    const request = http.expectOne((r) => r.method === 'POST' && r.url.endsWith('/support'));
    expect(request.request.headers.get('X-Shop-Account')).toBe('s');
    expect(request.request.body).toMatchObject({ topic: 'APPOINTMENT', reference: 'a1' });
    request.flush({
      id: 'r1',
      number: 'AS-1',
      topic: 'APPOINTMENT',
      referenceLabel: 'Appuntamento del 3 marzo',
      subject: 'Colore',
      status: 'OPEN',
      openedAt: TOMORROW,
      lastMessageAt: TOMORROW,
      messages: [
        { authorName: 'Giulia', body: 'Posso cambiare?', fromStaff: false, sentAt: TOMORROW },
      ],
    });
    await fixture.whenStable();
    expect(page().querySelector('details')?.textContent).toContain('In attesa di risposta');
  });
});
