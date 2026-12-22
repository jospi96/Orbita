import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BookingPage } from './booking-page';

const service = (id: string, name: string) => ({
  id,
  name,
  categoryId: null,
  price: 25,
  durationMinutes: 30,
  phases: [],
  requiredSkillIds: [],
  active: true,
});
const location = (id: string, name: string) => ({ id, name, openingHours: [] });

describe('BookingPage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<BookingPage>;
  const element = () => fixture.nativeElement as HTMLElement;
  const button = (text: string) =>
    Array.from(element().querySelectorAll('button')).find((b) => b.textContent?.trim() === text);
  const answer = async (path: string, body: object, status = 200) => {
    const requests = http.match((r) => r.url.endsWith(path));
    expect(requests.length).toBeGreaterThan(0);
    requests.forEach((r) => r.flush(body, { status, statusText: status === 200 ? 'OK' : 'KO' }));
    await fixture.whenStable();
  };

  beforeEach(async () => {
    localStorage.clear();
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
    fixture = TestBed.createComponent(BookingPage);
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  it('parte dalla prima sede e chiede di nuovo l’orario se cambiano i servizi', async () => {
    await answer('/locations', [location('l1', 'Centro'), location('l2', 'Mare')]);
    await answer('/services', [service('a', 'Taglio'), service('b', 'Piega')]);
    expect(element().querySelector('select')!.value).toBe('l1');

    const checks = () => element().querySelectorAll<HTMLInputElement>('.service input');
    checks()[0].click();
    await fixture.whenStable();
    button("Scegli l'operatore")!.click();
    await answer('/operators', { proposed: [{ id: 'o1', displayName: 'Anna' }], others: [] });
    button('Anna')!.click();
    await answer('/slots', ['2027-01-20T09:00:00Z']);
    element().querySelector<HTMLButtonElement>('fieldset:last-of-type .choices .btn')!.click();
    await fixture.whenStable();
    expect(button('Conferma prenotazione')).toBeDefined();

    checks()[1].click();
    await fixture.whenStable();
    expect(button('Conferma prenotazione')).toBeUndefined();
    expect(button('Anna')).toBeUndefined();
  });

  it('spiega che il link è sbagliato senza parole tecniche', async () => {
    const problem = { code: 'MALFORMED_REQUEST', detail: 'X-Tenant-ID non valido' };
    await answer('/locations', problem, 400);
    await answer('/services', problem, 400);
    expect(element().textContent).toContain('Questo link di prenotazione non è valido');
    expect(element().textContent).not.toContain('X-Tenant-ID');
    expect(localStorage.getItem('orbita.tenantId')).toBeNull();
  });

  it('avvisa quando non ci sono servizi da prenotare', async () => {
    await answer('/locations', []);
    await answer('/services', []);
    expect(element().textContent).toContain('Qui non ci sono servizi da prenotare online');
  });
});
