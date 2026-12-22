import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TenantStore } from '@core/tenant/tenant.store';
import { QuestionsChat } from './questions-chat';

const URL = '/api/v1/customer-area/questions';
const talk = (...bodies: string[]) => ({
  id: 'q1',
  number: 'AS-1',
  topic: 'OTHER',
  subject: bodies[0],
  status: 'OPEN',
  openedAt: '2026-12-22T10:00:00Z',
  lastMessageAt: '2026-12-22T10:00:00Z',
  messages: bodies.map((body, i) => ({
    body,
    fromStaff: i % 2 === 1,
    authorName: 'Anna',
    sentAt: '2026-12-22T10:00:00Z',
  })),
});

describe('QuestionsChat', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<QuestionsChat>;
  const element = () => fixture.nativeElement as HTMLElement;
  const type = (selector: string, value: string) => {
    const field = element().querySelector<HTMLInputElement>(selector)!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
  };
  const create = async (link?: string) => {
    fixture = TestBed.createComponent(QuestionsChat);
    fixture.componentRef.setInput('problem', () => 'errore');
    fixture.componentRef.setInput('link', link);
    await fixture.whenStable();
  };

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(TenantStore).set('t1');
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => fixture.destroy());

  it('chi non ha un account scrive con nome ed email e ritrova la conversazione', async () => {
    await create();
    type('[name=name]', 'Marta Neri');
    type('[name=email]', 'marta@example.com');
    type('textarea', 'Siete aperti lunedì?');
    await fixture.whenStable();
    element().querySelector('form')!.dispatchEvent(new Event('submit'));

    const request = http.expectOne({ method: 'POST', url: URL });
    expect(request.request.body).toMatchObject({ name: 'Marta Neri', email: 'marta@example.com' });
    request.flush({ token: 'segreto', conversation: talk('Siete aperti lunedì?') });
    await fixture.whenStable();
    expect(element().textContent).toContain('Siete aperti lunedì?');
    expect(element().textContent).toContain('marta@example.com');
    expect(element().querySelector('[name=email]')).toBeNull();

    fixture.destroy();
    http.match(() => true);
    await create();
    http.expectOne(`${URL}/segreto`).flush(talk('Siete aperti lunedì?', 'No, dal martedì'));
    await fixture.whenStable();
    expect(element().textContent).toContain('No, dal martedì');
  });

  it('un link che non esiste lo dice e lascia fare una domanda nuova', async () => {
    await create('inventato');
    http
      .expectOne(`${URL}/inventato`)
      .flush({ code: 'RESOURCE_NOT_FOUND' }, { status: 404, statusText: 'KO' });
    await fixture.whenStable();
    expect(element().textContent).toContain('Questo link non è più valido.');
    expect(element().querySelector('[name=email]')).not.toBeNull();
  });
});
