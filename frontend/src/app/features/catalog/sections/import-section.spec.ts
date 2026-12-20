import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ImportReportResponse } from '@core/api/generated/models';
import { ImportSection } from './import-section';

const REPORT: ImportReportResponse = {
  applied: false,
  rows: 2,
  productsCreated: 1,
  productsUpdated: 0,
  variantsCreated: 2,
  variantsUpdated: 0,
  brandsCreated: ['Orbita Wear'],
  attributeValuesCreated: [],
  categoriesCreated: [],
  errors: [],
};

function button(root: HTMLElement, label: string): HTMLButtonElement {
  return Array.from(root.querySelectorAll('button')).find((b) => b.textContent?.trim() === label)!;
}

describe('ImportSection', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ImportSection],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function pickFile(root: HTMLElement): Promise<void> {
    const input = root.querySelector<HTMLInputElement>('input[type=file]')!;
    const file = new File(['codice_prodotto;codice_variante;prezzo;aliquota_iva'], 'c.csv');
    Object.defineProperty(input, 'files', { value: [file] });
    input.dispatchEvent(new Event('change'));
  }

  it('imports only after a clean preview', async () => {
    const fixture = TestBed.createComponent(ImportSection);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
    expect(button(root, 'Importa').disabled).toBe(true);

    await pickFile(root);
    await fixture.whenStable();
    button(root, 'Anteprima').click();
    http.expectOne((r) => r.url.endsWith('/catalog/import/preview')).flush(REPORT);
    await fixture.whenStable();
    expect(root.textContent).toContain('Anteprima pronta');
    expect(button(root, 'Importa').disabled).toBe(false);

    button(root, 'Importa').click();
    http
      .expectOne((r) => r.url.endsWith('/catalog/import') && r.method === 'POST')
      .flush({ ...REPORT, applied: true });
    await fixture.whenStable();
    expect(root.textContent).toContain('Import completato');
  });

  it('blocks the import when the preview has errors', async () => {
    const fixture = TestBed.createComponent(ImportSection);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
    await pickFile(root);
    await fixture.whenStable();
    button(root, 'Anteprima').click();
    http
      .expectOne((r) => r.url.endsWith('/catalog/import/preview'))
      .flush({ ...REPORT, errors: [{ row: 2, message: 'Prezzo non valido' }] });
    await fixture.whenStable();
    expect(root.textContent).toContain('Prezzo non valido');
    expect(button(root, 'Importa').disabled).toBe(true);
  });
});
