import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  PurchaseOrderResponse,
  SupplierItemResponse,
  SupplierResponse,
  WarehouseResponse,
} from '@core/api/generated/models';
import {
  CatalogoLingueService,
  CatalogoProdottiService,
  MagazzinoFornitoriService,
  MagazzinoGiacenzeService,
  MagazzinoMagazziniService,
  MagazzinoOrdiniAiFornitoriService,
} from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { forkJoin, map, Observable, of, switchMap } from 'rxjs';

/** Articolo trovato con la ricerca: dal listino del fornitore o dal catalogo. */
export interface OrderCandidate {
  variantId: string;
  variantCode: string;
  title: string;
  label: string;
  /** Presente se l'articolo e' gia' nel listino del fornitore. */
  item: SupplierItemResponse | null;
}

/** Prodotto nuovo da mettere nel catalogo direttamente dall'ordine. */
interface ProductDraft {
  code: string;
  title: string;
  price: number | null;
  vatRate: number;
  barcode: string;
}

/** Riga dell'ordine in preparazione: codice e prezzo del fornitore si possono cambiare qui. */
export interface DraftLine {
  variantId: string;
  variantCode: string;
  title: string;
  label: string;
  item: SupplierItemResponse | null;
  supplierCode: string;
  unitCost: number | null;
  quantity: number | null;
}

/**
 * Nuovo ordine al fornitore: si cercano gli articoli per codice (del catalogo o del fornitore), si
 * aggiungono alle righe e si possono dare codici e prezzi nuovi, salvati nel listino del fornitore.
 */
@Component({
  selector: 'app-new-purchase-order-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="card stack">
        @if (editing(); as o) {
          <div class="row between">
            <h2>Modifica {{ o.number }} · {{ o.supplierName }}</h2>
            <button class="btn btn--ghost" type="button" (click)="created.emit(o.id)">
              Chiudi senza salvare
            </button>
          </div>
        } @else {
          <h2>Nuovo ordine fornitore</h2>
        }
        <div class="row">
          <label class="field">
            Fornitore
            <select
              name="supplier"
              [disabled]="!!editing()"
              [ngModel]="supplierId()"
              (ngModelChange)="selectSupplier($event)"
            >
              <option value="">Scegli…</option>
              @for (s of suppliers(); track s.id) {
                <option [value]="s.id">{{ s.name }}</option>
              }
            </select>
          </label>
          <label class="field">
            Arrivo in
            <select name="warehouse" [(ngModel)]="warehouseId">
              @for (w of warehouses(); track w.id) {
                <option [value]="w.id">{{ w.name }}</option>
              }
            </select>
          </label>
          <label class="field">
            Consegna prevista
            <input type="date" name="expectedOn" [(ngModel)]="expectedOn" />
          </label>
        </div>
        <label class="field">
          Note per il fornitore
          <input name="note" maxlength="1000" [(ngModel)]="note" />
        </label>
      </div>

      @if (supplierId()) {
        <div class="card stack">
          <form class="row" (ngSubmit)="search()">
            <label class="field grow">
              Cerca per codice
              <input
                name="q"
                placeholder="Codice articolo, codice del fornitore o nome"
                autocomplete="off"
                [(ngModel)]="query"
              />
            </label>
            <button class="btn btn--ghost" type="submit" [disabled]="!query.trim()">Cerca</button>
            <button class="btn btn--ghost" type="button" (click)="showPriceList()">
              Mostra listino
            </button>
            @if (canCreateProducts()) {
              <button class="btn btn--ghost" type="button" (click)="startProduct()">
                Nuovo prodotto
              </button>
            }
          </form>
          @if (productDraft(); as p) {
            <form class="stack new-product" (ngSubmit)="createProduct(p)">
              <h3>Nuovo prodotto nel catalogo</h3>
              <div class="row">
                <label class="field">
                  Codice
                  <input name="pCode" required maxlength="64" [(ngModel)]="p.code" />
                </label>
                <label class="field grow">
                  Nome
                  <input name="pTitle" required maxlength="200" [(ngModel)]="p.title" />
                </label>
                <label class="field">
                  Prezzo di vendita
                  <input
                    class="narrow"
                    name="pPrice"
                    type="number"
                    min="0"
                    step="0.01"
                    required
                    [(ngModel)]="p.price"
                  />
                </label>
                <label class="field">
                  IVA %
                  <input
                    class="narrow"
                    name="pVat"
                    type="number"
                    min="0"
                    max="100"
                    required
                    [(ngModel)]="p.vatRate"
                  />
                </label>
                <label class="field">
                  Codice a barre
                  <input name="pBarcode" maxlength="64" [(ngModel)]="p.barcode" />
                </label>
              </div>
              <p class="muted">
                Il prodotto nasce in bozza: lo completi e lo pubblichi dal Catalogo.
              </p>
              <div class="row">
                <button
                  class="btn btn--primary"
                  type="submit"
                  [disabled]="busy() || !p.code.trim() || !p.title.trim() || p.price === null"
                >
                  Crea e aggiungi all'ordine
                </button>
                <button class="btn btn--ghost" type="button" (click)="productDraft.set(null)">
                  Annulla
                </button>
              </div>
            </form>
          }
          @if (candidates(); as found) {
            <table class="table">
              <tbody>
                @for (c of found; track c.variantId) {
                  <tr>
                    <td>
                      <strong>{{ c.variantCode }}</strong>
                      <span class="muted">
                        {{ c.item?.supplierCode ? c.item?.supplierCode + ' · ' : '' }}{{ c.title
                        }}{{ c.label ? ' · ' + c.label : '' }}
                      </span>
                    </td>
                    <td class="muted">{{ c.item ? 'Nel listino' : 'Nuovo per il fornitore' }}</td>
                    <td class="actions">
                      @if (inOrder(c.variantId)) {
                        <span class="muted">Aggiunto</span>
                      } @else {
                        <button class="btn btn--small btn--ghost" type="button" (click)="add(c)">
                          Aggiungi
                        </button>
                      }
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td class="muted">
                      Nessun articolo con questo codice nel catalogo.
                      @if (canCreateProducts()) {
                        Puoi crearlo con "Nuovo prodotto".
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          }
        </div>

        <div class="card stack">
          <h2>Righe dell'ordine</h2>
          <div class="scroll">
            <table class="table">
              <thead>
                <tr>
                  <th>Articolo</th>
                  <th>Codice fornitore</th>
                  <th class="num">Prezzo</th>
                  <th class="num">Quantità</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                @for (l of lines(); track l.variantId) {
                  <tr>
                    <td>
                      <strong>{{ l.variantCode }}</strong>
                      <div class="muted">{{ l.title }}{{ l.label ? ' · ' + l.label : '' }}</div>
                    </td>
                    <td>
                      <input
                        class="code"
                        maxlength="64"
                        [attr.aria-label]="'Codice fornitore di ' + l.variantCode"
                        [(ngModel)]="l.supplierCode"
                      />
                    </td>
                    <td class="num">
                      <input
                        class="narrow"
                        type="number"
                        min="0"
                        step="0.01"
                        [attr.aria-label]="'Prezzo di ' + l.variantCode"
                        [(ngModel)]="l.unitCost"
                      />
                    </td>
                    <td class="num">
                      <input
                        class="narrow"
                        type="number"
                        min="1"
                        [attr.aria-label]="'Quantità di ' + l.variantCode"
                        [(ngModel)]="l.quantity"
                      />
                    </td>
                    <td class="actions">
                      <button class="btn btn--small btn--ghost" type="button" (click)="remove(l)">
                        Togli
                      </button>
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="5" class="muted">
                      Cerca un codice e aggiungi gli articoli da ordinare.
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <label class="check">
            <input type="checkbox" name="savePrices" [(ngModel)]="savePrices" />
            Salva codici e prezzi nuovi nel listino del fornitore
          </label>
          <div>
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy() || !lines().length || !warehouseId"
              (click)="create()"
            >
              {{ editing() ? 'Salva modifiche' : 'Crea bozza' }}
            </button>
          </div>
        </div>
      }
    </div>
  `,
  styles: `
    .between {
      justify-content: space-between;
      align-items: center;
    }
    .grow {
      flex: 1 1 18rem;
    }
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
    .actions {
      text-align: right;
    }
    .narrow {
      width: 6rem;
    }
    .code {
      width: 10rem;
    }
    .new-product {
      border-top: 1px solid var(--color-border, #e5e7eb);
      padding-top: 0.75rem;
    }
    .check {
      display: flex;
      gap: 0.5rem;
      align-items: center;
    }
  `,
})
export class NewPurchaseOrderSection {
  private readonly api = inject(MagazzinoOrdiniAiFornitoriService);
  private readonly suppliersApi = inject(MagazzinoFornitoriService);
  private readonly stockApi = inject(MagazzinoGiacenzeService);
  private readonly productsApi = inject(CatalogoProdottiService);
  private readonly languagesApi = inject(CatalogoLingueService);
  private readonly session = inject(AuthSession);

  /** Bozza da modificare; senza, si prepara un ordine nuovo. */
  readonly editId = input<string | null>(null);
  /** Bozza creata o salvata: la pagina la apre negli ordini ai fornitori. */
  readonly created = output<string>();

  protected readonly suppliers = signal<SupplierResponse[]>([]);
  protected readonly warehouses = signal<WarehouseResponse[]>([]);
  protected readonly supplierId = signal('');
  protected readonly priceList = signal<SupplierItemResponse[]>([]);
  protected readonly candidates = signal<OrderCandidate[] | null>(null);
  protected readonly lines = signal<DraftLine[]>([]);
  protected readonly editing = signal<PurchaseOrderResponse | null>(null);
  protected readonly productDraft = signal<ProductDraft | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected warehouseId = '';
  protected expectedOn = '';
  protected note = '';
  protected query = '';
  protected savePrices = true;

  constructor() {
    this.suppliersApi.supplierList().subscribe({
      next: (list) => this.suppliers.set(list.filter((s) => s.active)),
      error: (e: unknown) => this.fail(e),
    });
    inject(MagazzinoMagazziniService)
      .warehouseList()
      .subscribe({
        next: (list) => {
          const active = list.filter((w) => w.active);
          this.warehouses.set(active);
          this.warehouseId ||= active[0]?.id ?? '';
        },
        error: (e: unknown) => this.fail(e),
      });
    effect(() => {
      const id = this.editId();
      untracked(() => (id ? this.loadDraft(id) : this.editing.set(null)));
    });
  }

  /** Carica la bozza con il listino del fornitore, per riconoscere codici e prezzi cambiati. */
  private loadDraft(id: string): void {
    this.api
      .purchaseOrderGet({ id })
      .pipe(
        switchMap((order) =>
          this.suppliersApi
            .supplierItems({ supplierId: order.supplierId })
            .pipe(map((items) => ({ order, items }))),
        ),
      )
      .subscribe({
        next: ({ order, items }) => {
          const byVariant = new Map(items.map((i) => [i.variantId, i]));
          this.editing.set(order);
          this.supplierId.set(order.supplierId);
          this.priceList.set(items);
          this.candidates.set(null);
          this.warehouseId = order.warehouseId;
          this.expectedOn = order.expectedOn ?? '';
          this.note = order.note ?? '';
          this.lines.set(
            order.lines.map((l) => ({
              variantId: l.variantId,
              variantCode: l.variantCode,
              title: l.title,
              label: l.label,
              item: byVariant.get(l.variantId) ?? null,
              supplierCode: l.supplierCode ?? '',
              unitCost: l.unitCost,
              quantity: l.quantity,
            })),
          );
        },
        error: (e: unknown) => this.fail(e),
      });
  }

  protected selectSupplier(id: string): void {
    this.supplierId.set(id);
    this.lines.set([]);
    this.candidates.set(null);
    this.priceList.set([]);
    if (id) {
      this.suppliersApi.supplierItems({ supplierId: id }).subscribe({
        next: (items) => this.priceList.set(items),
        error: (e: unknown) => this.fail(e),
      });
    }
  }

  /** Cerca nel listino del fornitore (anche per codice del fornitore) e nel catalogo. */
  protected search(): void {
    const q = this.query.trim();
    if (!q) {
      return;
    }
    const needle = q.toLowerCase();
    const fromList = this.priceList().filter((i) =>
      [i.variantCode, i.supplierCode ?? '', i.title].some((v) => v.toLowerCase().includes(needle)),
    );
    this.stockApi.stockOverview({ q, page: 0, size: 20 }).subscribe({
      next: (page) => {
        const byVariant = new Map(this.priceList().map((i) => [i.variantId, i]));
        const found: OrderCandidate[] = fromList.map(fromItem);
        for (const r of page.items) {
          if (!found.some((c) => c.variantId === r.variantId)) {
            found.push({
              variantId: r.variantId,
              variantCode: r.variantCode,
              title: r.title,
              label: r.label,
              item: byVariant.get(r.variantId) ?? null,
            });
          }
        }
        const exact = found.filter(
          (c) =>
            c.variantCode.toLowerCase() === needle ||
            (c.item?.supplierCode ?? '').toLowerCase() === needle,
        );
        // Codice esatto (es. letto con il lettore): va subito nell'ordine.
        if (exact.length === 1 && !this.inOrder(exact[0].variantId)) {
          this.add(exact[0]);
          this.query = '';
          this.candidates.set(null);
          return;
        }
        this.candidates.set(found);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected canCreateProducts(): boolean {
    return this.session.can('PRODUCTS_MANAGE');
  }

  /** Apre il modulo del prodotto nuovo, con il codice appena cercato. */
  protected startProduct(): void {
    this.productDraft.set({
      code: this.query.trim(),
      title: '',
      price: null,
      vatRate: 22,
      barcode: '',
    });
  }

  /** Crea il prodotto con la sua variante predefinita e la mette nell'ordine. */
  protected createProduct(p: ProductDraft): void {
    this.busy.set(true);
    this.error.set(null);
    this.languagesApi
      .catalogSettingsGet()
      .pipe(
        switchMap((settings) =>
          this.productsApi.productCreate({
            body: {
              code: p.code.trim(),
              type: 'PHYSICAL',
              vatRate: p.vatRate,
              price: p.price ?? 0,
              barcode: p.barcode.trim() || undefined,
              translations: [
                { language: settings.defaultLanguage, title: p.title.trim(), description: null },
              ],
            },
          }),
        ),
      )
      .subscribe({
        next: (product) => {
          this.busy.set(false);
          const variant = product.variants[0];
          if (variant) {
            this.add({
              variantId: variant.id,
              variantCode: variant.code,
              title: p.title.trim(),
              label: '',
              item: null,
            });
          }
          this.productDraft.set(null);
          this.candidates.set(null);
          this.query = '';
        },
        error: (e: unknown) => this.fail(e),
      });
  }

  protected showPriceList(): void {
    this.candidates.set(this.priceList().map(fromItem));
  }

  protected inOrder(variantId: string): boolean {
    return this.lines().some((l) => l.variantId === variantId);
  }

  protected add(c: OrderCandidate): void {
    this.error.set(null);
    this.lines.update((list) => [
      ...list,
      {
        variantId: c.variantId,
        variantCode: c.variantCode,
        title: c.title,
        label: c.label,
        item: c.item,
        supplierCode: c.item?.supplierCode ?? '',
        unitCost: c.item?.purchasePrice ?? null,
        quantity: 1,
      },
    ]);
  }

  protected remove(line: DraftLine): void {
    this.lines.update((list) => list.filter((l) => l !== line));
  }

  protected create(): void {
    const lines = this.lines();
    if (lines.some((l) => !l.quantity || l.quantity < 1)) {
      this.error.set('Ogni riga deve avere almeno un pezzo.');
      return;
    }
    const supplierId = this.supplierId();
    const updates = this.savePrices ? lines.filter(changed) : [];
    const saves: Observable<unknown>[] = updates.map((l) =>
      this.suppliersApi.supplierSaveItem({
        body: {
          supplierId,
          variantId: l.variantId,
          supplierCode: l.supplierCode.trim() || undefined,
          purchasePrice: l.unitCost ?? undefined,
          leadTimeDays: l.item?.leadTimeDays ?? 7,
          preferred: l.item?.preferred ?? false,
        },
      }),
    );
    this.busy.set(true);
    this.error.set(null);
    (saves.length ? forkJoin(saves) : of([]))
      .pipe(
        switchMap(() => {
          const body = {
            supplierId,
            warehouseId: this.warehouseId,
            expectedOn: this.expectedOn || undefined,
            note: this.note.trim() || undefined,
            lines: lines.map((l) => ({
              variantId: l.variantId,
              quantity: l.quantity ?? 1,
              unitCost: l.unitCost ?? undefined,
            })),
          };
          const editing = this.editing();
          return editing
            ? this.api.purchaseOrderUpdate({ id: editing.id, body })
            : this.api.purchaseOrderCreate({ body });
        }),
        map((order) => order.id),
      )
      .subscribe({
        next: (id) => {
          this.busy.set(false);
          this.lines.set([]);
          this.candidates.set(null);
          this.note = '';
          this.expectedOn = '';
          this.editing.set(null);
          this.created.emit(id);
        },
        error: (e: unknown) => this.fail(e),
      });
  }

  private fail(e: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(e));
  }
}

function fromItem(i: SupplierItemResponse): OrderCandidate {
  return {
    variantId: i.variantId,
    variantCode: i.variantCode,
    title: i.title,
    label: i.label,
    item: i,
  };
}

/** Codice o prezzo diversi dal listino (o articolo nuovo per il fornitore). */
function changed(l: DraftLine): boolean {
  const code = l.supplierCode.trim() || null;
  return !l.item || code !== l.item.supplierCode || (l.unitCost ?? null) !== l.item.purchasePrice;
}
