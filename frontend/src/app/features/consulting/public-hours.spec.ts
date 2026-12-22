import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { PublicHours } from './public-hours';

const HOURS = {
  companyName: 'Consulenza Demo',
  clientName: 'Acme',
  project: 'C-00001 Portale',
  month: '2027-03-01',
  contactName: 'Bruna Neri',
  status: 'SENT',
  answeredBy: null,
  note: null,
  rows: [{ day: '2027-03-01', employeeName: 'Ada Rossi', description: 'Analisi', hours: 7.5 }],
  total: 7.5,
};

describe('PublicHours', () => {
  it('needs a reason when the hours are wrong', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(PublicHours);
    fixture.componentRef.setInput('token', 'segreto');
    await fixture.whenStable();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne((r) => r.url.endsWith('/api/public/hours/segreto')).flush(HOURS);
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain('7,5 ore');

    element.querySelector<HTMLButtonElement>('form button[type=button]')!.click();
    await fixture.whenStable();
    const submit = element.querySelector<HTMLButtonElement>('button[type=submit]')!;
    expect(submit.disabled).toBe(true);
    const note = element.querySelector('textarea')!;
    note.value = 'Lunedì eravamo chiusi';
    note.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    submit.click();
    const request = http.expectOne((r) => r.url.endsWith('/segreto/answer'));
    expect(request.request.body).toEqual({
      confirmed: false,
      name: 'Bruna Neri',
      note: 'Lunedì eravamo chiusi',
    });
    request.flush({ ...HOURS, status: 'DISPUTED', note: 'Lunedì eravamo chiusi' });
    await fixture.whenStable();
    expect(element.querySelector('form')).toBeNull();
  });
});
