import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AuthSession } from '@core/auth/auth-session';
import { DocumentResponse } from '@core/api/generated/models';
import { EU_STANDARD_RATES } from './sections/eu-vat-rates';
import { DocumentsSection } from './sections/documents-section';
import { VatRulesSection } from './sections/vat-rules-section';

const DOCUMENT: DocumentResponse = {
  id: 'd1',
  type: 'INVOICE',
  number: '1/2026',
  issueDate: '2026-12-22',
  orderId: 'o1',
  orderNumber: 'W-00001',
  relatedNumber: null,
  recipient: {
    name: 'Anna Rossi',
    taxCode: 'RSSNNA80A41L219X',
    vatId: null,
    sdiCode: null,
    pec: null,
    address: {
      line: 'Via Po 1',
      postalCode: '10100',
      city: 'Torino',
      province: 'TO',
      country: 'IT',
    },
  },
  reason: null,
  subject: null,
  dueOn: null,
  lines: [],
  vatSummary: [],
  taxable: 37.62,
  vat: 8.28,
  total: 45.9,
  stampDuty: 0,
  sdiStatus: 'REJECTED',
  sdiProvider: 'Aruba',
  sdiMessage: '00305 partita IVA inesistente',
  sentAt: null,
  outcomeAt: null,
  fileName: 'IT01_00001.xml',
  correctable: true,
};

describe('Fatturazione', () => {
  let http: HttpTestingController;
  const permissions = signal<string[]>([]);

  beforeEach(() => {
    permissions.set(['INVOICES_READ', 'INVOICES_MANAGE']);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthSession, useValue: { can: (p: string) => permissions().includes(p) } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  function documents(configured: boolean) {
    const fixture = TestBed.createComponent(DocumentsSection);
    fixture.detectChanges();
    http
      .expectOne((r) => r.url.endsWith('/billing/settings'))
      .flush({
        settings: configured ? {} : null,
        provider: configured ? 'Aruba' : null,
      });
    http.expectOne((r) => r.url.endsWith('/billing/issues')).flush([]);
    http
      .expectOne((r) => r.url.endsWith('/billing/documents'))
      .flush({
        items: configured ? [{ ...DOCUMENT, recipientName: 'Anna Rossi' }] : [],
        total: configured ? 1 : 0,
        page: 0,
        size: 20,
      });
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  function button(element: HTMLElement, text: string): HTMLButtonElement | undefined {
    return [...element.querySelectorAll('button')].find((b) => b.textContent?.trim() === text);
  }

  it('finché mancano i dati fiscali invita a compilarli', () => {
    const { fixture, element } = documents(false);
    const configure = vi.fn();
    fixture.componentInstance.configure.subscribe(configure);

    button(element, 'Compila i dati fiscali')!.click();

    expect(configure).toHaveBeenCalled();
    expect(button(element, 'Fattura per un ordine')).toBeUndefined();
  });

  it('di una fattura scartata mostra il motivo e fa correggere il cliente', async () => {
    const { fixture, element } = documents(true);
    button(element, '1/2026')!.click();
    fixture.detectChanges();
    http.expectOne((r) => r.url.endsWith('/billing/documents/d1')).flush(DOCUMENT);
    fixture.detectChanges();
    expect(element.textContent).toContain('00305 partita IVA inesistente');
    expect(button(element, 'Invia allo SDI')).toBeUndefined();

    button(element, 'Correggi il cliente')!.click();
    fixture.detectChanges();
    await fixture.whenStable();
    const line = element.querySelector<HTMLInputElement>('input[name="recipientLine"]')!;
    expect(line.value).toBe('Via Po 1');
    line.value = 'Via Po 2';
    line.dispatchEvent(new Event('input'));
    button(element, 'Salva')!.click();

    const request = http.expectOne((r) => r.url.endsWith('/billing/documents/d1/recipient'));
    expect(request.request.body.address.line).toBe('Via Po 2');
    request.flush({ ...DOCUMENT, sdiStatus: 'READY', sdiMessage: null });
    fixture.detectChanges();
    expect(button(element, 'Invia allo SDI')).toBeDefined();
  });

  it('chi può solo consultare non vede le azioni', () => {
    permissions.set(['INVOICES_READ']);
    const { fixture, element } = documents(true);
    button(element, '1/2026')!.click();
    fixture.detectChanges();
    http.expectOne((r) => r.url.endsWith('/billing/documents/d1')).flush(DOCUMENT);
    fixture.detectChanges();

    expect(button(element, 'PDF')).toBeDefined();
    expect(button(element, 'Correggi il cliente')).toBeUndefined();
    expect(button(element, 'Fattura per un ordine')).toBeUndefined();
  });

  it('aggiunge i paesi UE che mancano senza toccare le regole presenti', async () => {
    const fixture = TestBed.createComponent(VatRulesSection);
    fixture.detectChanges();
    const germany = {
      country: 'DE',
      consumerTreatment: 'DESTINATION',
      standardRate: 19,
      reducedRate: 7,
      consumerNature: 'N3.2',
      consumerNote: null,
      businessTreatment: 'EXEMPT',
      businessNature: 'N3.2',
      businessNote: null,
    };
    http.expectOne((r) => r.url.endsWith('/vat-rules')).flush([germany]);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    button(element, 'Aggiungi i paesi UE con OSS')!.click();
    fixture.detectChanges();
    await fixture.whenStable();
    button(element, 'Salva')!.click();

    const body = http.expectOne((r) => r.method === 'PUT').request.body;
    expect(body).toHaveLength(Object.keys(EU_STANDARD_RATES).length);
    expect(body[0]).toEqual(germany);
    expect(body.every((r: { standardRate: number }) => r.standardRate > 0)).toBe(true);
  });
});
