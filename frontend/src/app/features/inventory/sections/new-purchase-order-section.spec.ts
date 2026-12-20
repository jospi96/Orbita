import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { SupplierItemResponse } from '@core/api/generated/models';
import { NewPurchaseOrderSection } from './new-purchase-order-section';

const BOTTLE: SupplierItemResponse = {
  id: 'i1',
  supplierId: 's1',
  supplierName: 'Lumen Srl',
  variantId: 'v1',
  variantCode: 'BORRACCIA-500',
  supplierCode: 'LU-BORRACCIA-500',
  title: 'Borraccia termica 500 ml',
  label: '',
  purchasePrice: 5,
  leadTimeDays: 14,
  preferred: true,
};

function stockRow(variantId: string, code: string) {
  return { variantId, variantCode: code, title: 'Lampada', label: '' };
}

describe('NewPurchaseOrderSection', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<NewPurchaseOrderSection>;
  let root: HTMLElement;

  beforeEach(async () => {
    localStorage.setItem(
      'orbita.session',
      JSON.stringify({
        accessToken: 'a',
        refreshToken: 'r',
        user: {
          id: 'u1',
          email: 'admin@negozio-demo.it',
          displayName: 'Admin',
          tenantId: 't1',
          superAdmin: false,
          roles: ['ADMIN'],
          permissions: ['PRODUCTS_MANAGE', 'INVENTORY_MANAGE'],
          memberships: [],
        },
      }),
    );
    await TestBed.configureTestingModule({
      imports: [NewPurchaseOrderSection],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(NewPurchaseOrderSection);
    http
      .expectOne((r) => r.url.endsWith('/inventory/suppliers'))
      .flush([{ id: 's1', name: 'Lumen Srl', active: true }]);
    http
      .expectOne((r) => r.url.endsWith('/inventory/warehouses'))
      .flush([{ id: 'w1', name: 'Negozio', active: true }]);
    await fixture.whenStable();
    root = fixture.nativeElement as HTMLElement;
    const supplier = root.querySelector<HTMLSelectElement>('select[name="supplier"]')!;
    supplier.value = 's1';
    supplier.dispatchEvent(new Event('change'));
    http.expectOne((r) => r.url.includes('/inventory/suppliers/items')).flush([BOTTLE]);
    await fixture.whenStable();
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  async function search(text: string, rows: unknown[]): Promise<void> {
    const input = root.querySelector<HTMLInputElement>('input[name="q"]')!;
    input.value = text;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    http
      .expectOne((r) => r.url.endsWith('/inventory/stock'))
      .flush({ items: rows, page: 0, size: 20, total: rows.length });
    await fixture.whenStable();
  }

  function button(label: string): HTMLButtonElement {
    return Array.from(root.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === label,
    )!;
  }

  it('adds an article straight away when the supplier code matches exactly', async () => {
    await search('lu-borraccia-500', []);
    const lines = root.querySelectorAll('tbody tr');
    expect(lines[lines.length - 1].textContent).toContain('BORRACCIA-500');
    expect(root.querySelector<HTMLInputElement>('input[name="q"]')!.value).toBe('');
  });

  it('saves a new supplier code for a catalog article and creates the draft', async () => {
    let created: string | undefined;
    fixture.componentInstance.created.subscribe((id) => (created = id));
    await search('LAMP', [stockRow('v2', 'LAMP-01'), stockRow('v3', 'LAMP-02')]);
    expect(root.textContent).toContain('Nuovo per il fornitore');
    button('Aggiungi').click();
    await fixture.whenStable();
    const code = root.querySelector<HTMLInputElement>(
      'input[aria-label="Codice fornitore di LAMP-01"]',
    )!;
    code.value = 'LU-LAMP';
    code.dispatchEvent(new Event('input'));
    await fixture.whenStable();

    button('Crea bozza').click();
    const save = http.expectOne((r) => r.url.endsWith('/inventory/suppliers/items'));
    expect(save.request.body).toMatchObject({
      supplierId: 's1',
      variantId: 'v2',
      supplierCode: 'LU-LAMP',
      leadTimeDays: 7,
    });
    save.flush({});
    const order = http.expectOne((r) => r.url.endsWith('/inventory/purchase-orders'));
    expect(order.request.body).toEqual({
      supplierId: 's1',
      warehouseId: 'w1',
      lines: [{ variantId: 'v2', quantity: 1 }],
    });
    order.flush({ id: 'po1' });
    expect(created).toBe('po1');
  });

  it('creates a new catalog product from the order and adds it as a line', async () => {
    await search('ZAINO-01', []);
    button('Nuovo prodotto').click();
    await fixture.whenStable();
    const title = root.querySelector<HTMLInputElement>('input[name="pTitle"]')!;
    title.value = 'Zaino da trekking';
    title.dispatchEvent(new Event('input'));
    const price = root.querySelector<HTMLInputElement>('input[name="pPrice"]')!;
    price.value = '39.9';
    price.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(root.querySelector<HTMLInputElement>('input[name="pCode"]')!.value).toBe('ZAINO-01');

    button("Crea e aggiungi all'ordine").click();
    http
      .expectOne((r) => r.url.endsWith('/catalog/settings'))
      .flush({ defaultLanguage: 'it', languages: ['it'] });
    const create = http.expectOne((r) => r.url.endsWith('/catalog/products'));
    expect(create.request.body).toEqual({
      code: 'ZAINO-01',
      type: 'PHYSICAL',
      vatRate: 22,
      price: 39.9,
      translations: [{ language: 'it', title: 'Zaino da trekking', description: null }],
    });
    create.flush({ id: 'p9', variants: [{ id: 'v9', code: 'ZAINO-01' }] });
    await fixture.whenStable();
    expect(root.querySelector('input[aria-label="Quantità di ZAINO-01"]')).toBeTruthy();
  });

  it('loads a draft and saves it with an update', async () => {
    let saved: string | undefined;
    fixture.componentInstance.created.subscribe((id) => (saved = id));
    fixture.componentRef.setInput('editId', 'po7');
    await fixture.whenStable();
    http
      .expectOne((r) => r.url.endsWith('/inventory/purchase-orders/po7'))
      .flush({
        id: 'po7',
        number: 'OF-00007',
        supplierId: 's1',
        supplierName: 'Lumen Srl',
        warehouseId: 'w1',
        expectedOn: null,
        note: 'Urgente',
        lines: [
          {
            variantId: 'v1',
            variantCode: 'BORRACCIA-500',
            title: 'Borraccia termica 500 ml',
            label: '',
            supplierCode: 'LU-BORRACCIA-500',
            unitCost: 5,
            quantity: 6,
          },
        ],
      });
    http.expectOne((r) => r.url.includes('/inventory/suppliers/items')).flush([BOTTLE]);
    await fixture.whenStable();
    expect(root.querySelector('h2')?.textContent).toContain('Modifica OF-00007');

    button('Salva modifiche').click();
    const update = http.expectOne(
      (r) => r.method === 'PUT' && r.url.endsWith('/inventory/purchase-orders/po7'),
    );
    expect(update.request.body).toEqual({
      supplierId: 's1',
      warehouseId: 'w1',
      note: 'Urgente',
      lines: [{ variantId: 'v1', quantity: 6, unitCost: 5 }],
    });
    update.flush({ id: 'po7' });
    expect(saved).toBe('po7');
  });
});
