import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import {
  InventorySummaryResponse,
  StockRowResponse,
  WarehouseResponse,
} from '@core/api/generated/models';
import {
  CatalogoProdottiService,
  MagazzinoGiacenzeService,
  MagazzinoMagazziniService,
} from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

type Action = 'RECEIPT' | 'RETURN' | 'ADJUSTMENT' | 'TRANSFER';
type RuleKey = 'trackStock' | 'allowBackorder' | 'trackLots' | 'trackExpiry' | 'trackSerials';

const PAGE_SIZE = 25;

/** Situazione per variante: giacenza per magazzino, disponibilita' online, soglia e movimenti. */
@Component({
  selector: 'app-stock-section',
  imports: [FormsModule, Alert, DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (summary(); as s) {
        <div class="tiles">
          <div class="card tile">
            <span class="muted">Valore del magazzino</span>
            <strong>€ {{ s.value | number: '1.2-2' }}</strong>
          </div>
          <div class="card tile">
            <span class="muted">Varianti sotto scorta</span>
            <strong>{{ s.lowStock }}</strong>
          </div>
          <div class="card tile">
            <span class="muted">Magazzini</span>
            <strong>{{ s.warehouses }}</strong>
          </div>
        </div>
      }
      <div class="card stack">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (notice(); as message) {
          <app-alert tone="success">{{ message }}</app-alert>
        }
        <form class="row" (ngSubmit)="search(0)">
          <label class="field grow">
            Cerca per codice o titolo
            <input name="q" [(ngModel)]="query" />
          </label>
          <button class="btn btn--ghost" type="submit">Cerca</button>
        </form>
        <div class="scroll">
          <table class="table">
            <thead>
              <tr>
                <th>Variante</th>
                @for (w of warehouses(); track w.id) {
                  <th
                    class="num"
                    [title]="w.sellOnline ? 'Vendita online' : 'Non in vendita online'"
                  >
                    {{ w.name }}{{ w.sellOnline ? '' : ' *' }}
                  </th>
                }
                <th class="num">Prenotati</th>
                <th class="num">Disponibili online</th>
                <th class="num">Soglia</th>
                <th>Regole del prodotto</th>
                @if (canPublish()) {
                  <th title="Il prodotto compare nel negozio online">Online</th>
                }
                <th></th>
              </tr>
            </thead>
            <tbody>
              @for (r of rows(); track r.variantId) {
                <tr [class.low]="r.low">
                  <td>
                    <strong>{{ r.variantCode }}</strong>
                    <div class="muted small">{{ r.title }}{{ r.label ? ' · ' + r.label : '' }}</div>
                  </td>
                  @for (w of warehouses(); track w.id) {
                    <td class="num">{{ onHand(r, w.id) }}</td>
                  }
                  <td class="num">{{ r.reserved }}</td>
                  <td class="num">
                    @if (r.availableOnline === null) {
                      <span class="muted">Illimitata</span>
                    } @else {
                      {{ r.availableOnline }}
                      @if (r.low) {
                        <div><span class="badge badge--warning">Sotto scorta</span></div>
                      }
                    }
                  </td>
                  <td class="num">
                    <input
                      class="narrow"
                      type="number"
                      min="0"
                      [attr.aria-label]="'Soglia di ' + r.variantCode"
                      [ngModel]="r.reorderThreshold"
                      (change)="saveThreshold(r, $event)"
                    />
                  </td>
                  <td class="small">
                    <details>
                      <summary>{{ rulesSummary(r) }}</summary>
                      @for (rule of rules; track rule.key) {
                        <label class="check">
                          <input
                            type="checkbox"
                            [checked]="r[rule.key]"
                            (change)="toggleRule(r, rule.key)"
                          />
                          {{ rule.label }}
                        </label>
                      }
                    </details>
                  </td>
                  @if (canPublish()) {
                    <td class="small">
                      <label class="check" [title]="statusHint(r)">
                        <input
                          type="checkbox"
                          [attr.aria-label]="'Pubblica online ' + r.productCode"
                          [checked]="r.productStatus === 'PUBLISHED'"
                          [disabled]="busy()"
                          (change)="togglePublished(r, $event)"
                        />
                        {{ r.productStatus === 'PUBLISHED' ? 'Pubblicato' : 'Pubblica' }}
                      </label>
                    </td>
                  }
                  <td class="actions">
                    <button class="btn btn--small btn--ghost" type="button" (click)="open(r)">
                      Movimento
                    </button>
                  </td>
                </tr>
                @if (selected()?.variantId === r.variantId) {
                  <tr>
                    <td [attr.colspan]="columns()">
                      <form class="row movement" (ngSubmit)="submit(r)">
                        <label class="field">
                          Tipo
                          <select name="action" [(ngModel)]="action">
                            <option value="RECEIPT">Carico</option>
                            <option value="RETURN">Reso</option>
                            <option value="ADJUSTMENT">Rettifica (giacenza contata)</option>
                            <option value="TRANSFER">Trasferimento</option>
                          </select>
                        </label>
                        <label class="field">
                          {{ action === 'TRANSFER' ? 'Da' : 'Magazzino' }}
                          <select name="warehouse" required [(ngModel)]="warehouseId">
                            @for (w of warehouses(); track w.id) {
                              <option [value]="w.id">{{ w.name }}</option>
                            }
                          </select>
                        </label>
                        @if (action === 'TRANSFER') {
                          <label class="field">
                            A
                            <select name="target" required [(ngModel)]="targetId">
                              @for (w of warehouses(); track w.id) {
                                <option [value]="w.id">{{ w.name }}</option>
                              }
                            </select>
                          </label>
                        }
                        <label class="field">
                          {{ action === 'ADJUSTMENT' ? 'Giacenza contata' : 'Quantità' }}
                          <input
                            class="narrow"
                            name="quantity"
                            type="number"
                            min="0"
                            required
                            [(ngModel)]="quantity"
                          />
                        </label>
                        @if (action === 'RECEIPT' && r.trackLots) {
                          <label class="field">
                            Lotto
                            <input name="lot" maxlength="64" [(ngModel)]="lotCode" />
                          </label>
                        }
                        @if (action === 'RECEIPT' && r.trackExpiry) {
                          <label class="field">
                            Scadenza
                            <input name="expires" type="date" [(ngModel)]="expiresOn" />
                          </label>
                        }
                        @if (action === 'RECEIPT' && r.trackSerials) {
                          <label class="field">
                            Numeri di serie (uno per riga)
                            <textarea name="serials" rows="2" [(ngModel)]="serials"></textarea>
                          </label>
                        }
                        @if (action === 'RECEIPT') {
                          <label class="field">
                            Costo unitario €
                            <input
                              class="narrow"
                              name="cost"
                              type="number"
                              min="0"
                              step="0.01"
                              [(ngModel)]="unitCost"
                            />
                          </label>
                        }
                        <label class="field grow">
                          Nota
                          <input name="note" maxlength="500" [(ngModel)]="note" />
                        </label>
                        <button
                          class="btn btn--primary"
                          type="submit"
                          [disabled]="busy() || !warehouseId || quantity === null"
                        >
                          Registra
                        </button>
                        <button class="btn btn--ghost" type="button" (click)="selected.set(null)">
                          Annulla
                        </button>
                      </form>
                    </td>
                  </tr>
                }
              } @empty {
                <tr>
                  <td [attr.colspan]="columns()" class="muted">
                    Nessuna variante: crea i prodotti nel Catalogo.
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (warehouses().length) {
          <p class="muted small">* magazzino non in vendita online: non conta per il negozio.</p>
        }
        <div class="row">
          <button
            class="btn btn--ghost"
            type="button"
            [disabled]="page() === 0"
            (click)="search(page() - 1)"
          >
            Precedenti
          </button>
          <span class="muted">{{ total() }} varianti</span>
          <button
            class="btn btn--ghost"
            type="button"
            [disabled]="(page() + 1) * pageSize >= total()"
            (click)="search(page() + 1)"
          >
            Successive
          </button>
        </div>
      </div>
    </div>
  `,
  styles: `
    .tiles {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(12rem, 45%), 1fr));
      gap: 1rem;
    }
    .tile {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
    }
    .tile strong {
      font-size: 1.5rem;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }
    summary {
      max-width: 9rem;
      overflow: hidden;
      text-overflow: ellipsis;
      cursor: pointer;
      white-space: nowrap;
    }
    details .check {
      padding: 0.2rem 0;
    }
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
    .scroll .table th,
    .scroll .table td {
      padding-inline: 0.5rem;
    }
    th.num {
      white-space: normal;
    }
    input.narrow[type='number'] {
      width: 4.5rem;
    }
    .grow {
      flex: 1;
    }
    .small {
      font-size: 0.85rem;
    }
    .check {
      display: flex;
      gap: 0.35rem;
      align-items: center;
      white-space: nowrap;
    }
    .actions {
      text-align: right;
    }
    .low td:first-child {
      border-left: 3px solid var(--color-warning, #d97706);
    }
    .movement {
      align-items: flex-end;
      flex-wrap: wrap;
    }
  `,
})
export class StockSection {
  private readonly api = inject(MagazzinoGiacenzeService);
  private readonly warehousesApi = inject(MagazzinoMagazziniService);
  private readonly products = inject(CatalogoProdottiService);
  private readonly session = inject(AuthSession);

  protected readonly pageSize = PAGE_SIZE;
  protected readonly rows = signal<StockRowResponse[]>([]);
  protected readonly warehouses = signal<WarehouseResponse[]>([]);
  protected readonly summary = signal<InventorySummaryResponse | null>(null);
  protected readonly total = signal(0);
  protected readonly page = signal(0);
  protected readonly selected = signal<StockRowResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  /**
   * Pubblicazione online dal magazzino: solo se l'azienda ha l'e-commerce attivo
   * (STOREFRONT_MANAGE esiste solo con il modulo) e l'utente puo' modificare i prodotti.
   */
  protected readonly canPublish = computed(
    () => this.session.can('STOREFRONT_MANAGE') && this.session.can('PRODUCTS_MANAGE'),
  );
  protected readonly columns = computed(
    () => this.warehouses().length + (this.canPublish() ? 7 : 6),
  );

  protected query = '';
  protected action: Action = 'RECEIPT';
  protected warehouseId = '';
  protected targetId = '';
  protected quantity: number | null = null;
  protected unitCost: number | null = null;
  protected note = '';
  protected lotCode = '';
  protected expiresOn = '';
  protected serials = '';
  protected readonly rules: readonly { key: RuleKey; label: string }[] = [
    { key: 'trackStock', label: 'Segue la giacenza' },
    { key: 'allowBackorder', label: 'Vendita sotto zero' },
    { key: 'trackLots', label: 'Lotti' },
    { key: 'trackExpiry', label: 'Scadenze' },
    { key: 'trackSerials', label: 'Numeri di serie' },
  ];

  /** Regole attive in breve; le caselle si aprono con un clic. */
  protected rulesSummary(row: StockRowResponse): string {
    const active = this.rules.filter((rule) => row[rule.key]).map((rule) => rule.label);
    return active.length ? active.join(', ') : 'Nessuna regola';
  }

  constructor() {
    this.warehousesApi.warehouseList().subscribe({
      next: (list) => this.warehouses.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    this.search(0);
  }

  protected onHand(row: StockRowResponse, warehouseId: string): number {
    return row.warehouses.find((w) => w.warehouseId === warehouseId)?.onHand ?? 0;
  }

  protected statusHint(row: StockRowResponse): string {
    switch (row.productStatus) {
      case 'PUBLISHED':
        return 'In vendita nel negozio online. Togli la spunta per venderlo solo in sede.';
      case 'LOCAL':
        return 'In vendita solo in sede. Spunta per pubblicarlo anche online.';
      default:
        return 'In bozza. Spunta per pubblicarlo online.';
    }
  }

  /** Pubblica o ritira il prodotto (tutte le sue varianti); ritirato resta in vendita in sede. */
  protected togglePublished(row: StockRowResponse, event: Event): void {
    const input = event.target as HTMLInputElement;
    const status = input.checked ? 'PUBLISHED' : 'LOCAL';
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    this.products.productChangeStatus({ id: row.productId, body: { status } }).subscribe({
      next: () => {
        this.busy.set(false);
        this.rows.update((rows) =>
          rows.map((r) => (r.productId === row.productId ? { ...r, productStatus: status } : r)),
        );
        this.notice.set(
          status === 'PUBLISHED'
            ? `${row.title} è pubblicato nel negozio online.`
            : `${row.title} non è più nel negozio online (resta in vendita in sede).`,
        );
      },
      error: (e: unknown) => {
        this.busy.set(false);
        input.checked = !input.checked;
        this.error.set(problemMessage(e));
      },
    });
  }

  protected search(page: number): void {
    this.api.stockOverview({ q: this.query.trim() || null, page, size: PAGE_SIZE }).subscribe({
      next: (result) => {
        this.rows.set(result.items);
        this.total.set(result.total);
        this.page.set(result.page);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    this.api.stockSummary().subscribe({
      next: (s) => this.summary.set(s),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected open(row: StockRowResponse): void {
    const first = this.warehouses()[0]?.id ?? '';
    this.action = 'RECEIPT';
    this.warehouseId = first;
    this.targetId = this.warehouses()[1]?.id ?? first;
    this.quantity = null;
    this.unitCost = null;
    this.note = '';
    this.lotCode = '';
    this.expiresOn = '';
    this.serials = '';
    this.notice.set(null);
    this.selected.set(row);
  }

  protected submit(row: StockRowResponse): void {
    const quantity = this.quantity ?? 0;
    const note = this.note.trim() || undefined;
    const call: Observable<unknown> =
      this.action === 'TRANSFER'
        ? this.api.stockTransfer({
            body: {
              fromWarehouseId: this.warehouseId,
              toWarehouseId: this.targetId,
              variantId: row.variantId,
              quantity,
              note,
            },
          })
        : this.api.stockRecord({
            body: {
              type: this.action,
              warehouseId: this.warehouseId,
              variantId: row.variantId,
              quantity,
              unitCost: this.action === 'RECEIPT' ? (this.unitCost ?? undefined) : undefined,
              note,
              lotCode: this.lotCode.trim() || undefined,
              expiresOn: this.expiresOn || undefined,
              serials: this.serials
                .split('\n')
                .map((x) => x.trim())
                .filter((x) => x),
            },
          });
    this.busy.set(true);
    this.error.set(null);
    call.subscribe({
      next: () => {
        this.busy.set(false);
        this.selected.set(null);
        this.notice.set('Movimento registrato.');
        this.search(this.page());
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected saveThreshold(row: StockRowResponse, event: Event): void {
    const raw = (event.target as HTMLInputElement).value;
    const reorderThreshold = raw === '' ? null : Number(raw);
    this.api
      .stockUpdateThreshold({
        variantId: row.variantId,
        body: { reorderThreshold: reorderThreshold ?? undefined },
      })
      .subscribe({
        next: (updated) => this.replace(updated),
        error: (e: unknown) => this.fail(e),
      });
  }

  /** Le regole valgono per tutte le varianti del prodotto: dopo il salvataggio si ricarica. */
  protected toggleRule(row: StockRowResponse, key: RuleKey): void {
    const next = {
      trackStock: row.trackStock,
      allowBackorder: row.allowBackorder,
      trackLots: row.trackLots,
      trackExpiry: row.trackExpiry,
      trackSerials: row.trackSerials,
      [key]: !row[key],
    };
    this.api.stockUpdatePolicy({ productId: row.productId, body: next }).subscribe({
      next: () => this.search(this.page()),
      error: (e: unknown) => this.fail(e),
    });
  }

  private replace(row: StockRowResponse): void {
    this.rows.update((list) => list.map((r) => (r.variantId === row.variantId ? row : r)));
    this.api.stockSummary().subscribe({ next: (s) => this.summary.set(s) });
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}
