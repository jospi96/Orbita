import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { TenantStore } from '@core/tenant/tenant.store';
import { QuestionsLauncher } from './questions-launcher';

const message = (body: string, fromStaff: boolean, automatic = false) => ({
  body,
  fromStaff,
  automatic,
  authorName: 'Anna',
  sentAt: '2026-12-22T10:00:00Z',
});

describe('QuestionsLauncher', () => {
  it('segnala la risposta arrivata a finestra chiusa finché il cliente non apre', async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(TenantStore).set('t1');
    localStorage.setItem('orbita.questions.t1.guest', 'segreto');
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(QuestionsLauncher);
    fixture.componentRef.setInput('problem', () => 'errore');
    const element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
    http.expectOne('/api/v1/customer-area/questions/segreto').flush({
      id: 'q1',
      status: 'ANSWERED',
      operatorRequested: false,
      messages: [message('Siete aperti?', false), message('Sì, fino alle 19', true, true)],
    });
    await fixture.whenStable();
    expect(element.querySelector('.count')?.textContent).toBe('1');
    expect(element.textContent).toContain('Hai una nuova risposta');

    element.querySelector<HTMLButtonElement>('.launcher')!.click();
    await fixture.whenStable();
    expect(element.querySelector('dialog')!.open).toBe(true);
    expect(element.querySelector('.count')).toBeNull();
    expect(element.textContent).toContain('Assistente automatico');
    expect(element.textContent).toContain('Parla con una persona');
    expect(localStorage.getItem('orbita.questions.seen.segreto')).toBe('1');
    fixture.destroy();
  });
});
