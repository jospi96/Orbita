import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { OrderFormatEditor } from './order-format-editor';

describe('OrderFormatEditor', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [OrderFormatEditor],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('saves the chosen columns in their order with the new names', async () => {
    const fixture = TestBed.createComponent(OrderFormatEditor);
    fixture.componentRef.setInput('supplierId', 's1');
    await fixture.whenStable();
    http
      .expectOne((r) => r.url.endsWith('/suppliers/s1/order-format'))
      .flush({
        supplierId: 's1',
        separator: ';',
        decimalComma: true,
        includeHeader: true,
        custom: false,
        columns: [
          { field: 'SUPPLIER_CODE', header: 'codice_fornitore' },
          { field: 'QUANTITY', header: 'quantita' },
        ],
      });
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;

    const barcode = root.querySelector<HTMLInputElement>(
      'input[aria-label="Esporta Codice a barre"]',
    )!;
    barcode.click();
    await fixture.whenStable();
    const name = root.querySelector<HTMLInputElement>(
      'input[aria-label="Colonna di Codice a barre"]',
    )!;
    name.value = 'EAN';
    name.dispatchEvent(new Event('input'));
    root.querySelector<HTMLButtonElement>('button[aria-label="Sposta su Quantità"]')!.click();
    await fixture.whenStable();
    expect(root.textContent).toContain('Anteprima: quantita;codice_fornitore;EAN');

    Array.from(root.querySelectorAll('button'))
      .find((b) => b.textContent?.trim() === 'Salva formato')!
      .click();
    const save = http.expectOne((r) => r.method === 'PUT');
    expect(save.request.body).toEqual({
      separator: ';',
      decimalComma: true,
      includeHeader: true,
      columns: [
        { field: 'QUANTITY', header: 'quantita' },
        { field: 'SUPPLIER_CODE', header: 'codice_fornitore' },
        { field: 'BARCODE', header: 'EAN' },
      ],
    });
    save.flush({
      supplierId: 's1',
      separator: ';',
      decimalComma: true,
      includeHeader: true,
      custom: true,
      columns: save.request.body.columns,
    });
  });
});
