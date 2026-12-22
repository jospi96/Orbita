import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SupportRequestResponse } from '@core/api/generated/models';
import { SupportPage } from './support-page';

const REQUEST: SupportRequestResponse = {
  id: 'r1',
  number: 'AS-1',
  topic: 'ORDER',
  referenceId: 'o1',
  referenceLabel: 'Ordine W-00001',
  subject: 'Pacco rovinato',
  status: 'OPEN',
  guest: false,
  customerName: 'Giulia Rossi',
  customerEmail: 'giulia@example.com',
  customerPhone: null,
  openedAt: '2027-03-01T10:00:00Z',
  lastMessageAt: '2027-03-01T10:00:00Z',
  closedAt: null,
  messages: [
    {
      authorName: 'Giulia Rossi',
      body: 'La scatola è aperta',
      fromStaff: false,
      automatic: false,
      sentAt: '2027-03-01T10:00:00Z',
    },
  ],
};

describe('SupportPage', () => {
  it('legge una richiesta e risponde al cliente', async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(SupportPage);
    const page = fixture.nativeElement as HTMLElement;
    const list = async (items: object[]) => {
      http
        .expectOne((r) => r.url.endsWith('/support/requests') && r.params.get('status') === 'OPEN')
        .flush({ items, open: items.length, page: 0, size: 25, total: items.length });
      await fixture.whenStable();
    };
    await fixture.whenStable();
    await list([REQUEST]);
    expect(page.querySelector('.tabs .badge')?.textContent).toBe('1');

    page.querySelector<HTMLButtonElement>('.item')!.click();
    http.expectOne((r) => r.url.endsWith('/requests/r1')).flush(REQUEST);
    await fixture.whenStable();
    expect(page.querySelector('article')?.textContent).toContain('La scatola è aperta');

    const text = page.querySelector('textarea')!;
    text.value = 'Te ne mandiamo un altro';
    text.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    page.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    const answer = http.expectOne((r) => r.url.endsWith('/requests/r1/messages'));
    expect(answer.request.body).toEqual({ message: 'Te ne mandiamo un altro' });
    answer.flush({ ...REQUEST, status: 'ANSWERED' });
    await fixture.whenStable();
    await list([]);
    expect(page.querySelector('article .badge')?.textContent).toBe('Risposto');
    http.verify();
  });
});
