import { DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ReorderResponse,
  ReorderRow,
  SpecialOrderResponse,
  WarehouseResponse,
} from '@core/api/generated/models';
import {
  MagazzinoMagazziniService,
  MagazzinoOrdiniAiFornitoriService,
  MagazzinoRiordinoService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatMoney } from '@shared/util/format';

interface Group {
  supplierId: string | null;
  supplierName: string;
  rows: ReorderRow[];
}

/** Riordino per fornitore: giorni di copertura, quantita' suggerita, CSV e bozza d'ordine. */
@Component({
  selector: 'app-reorder-section',
  imports: [FormsModule, Alert, DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (report(); as r) {
        <p class="muted">
          Media delle vendite degli ultimi {{ r.periodDays }} giorni. Quantità suggerita = vendite
          attese nei giorni di consegna più {{ r.safetyDays }} giorni di scorta, meno la giacenza
          libera e la merce già ordinata. Periodo e scorta si cambiano in Impostazioni.
        </p>
      }
      <label class="field">
        Magazzino di arrivo per i nuovi ordini
        <select name="warehouse" [(ngModel)]="warehouseId">
          @for (w of warehouses(); track w.id) {
            <option [value]="w.id">{{ w.name }}</option>
          }
        </select>
      </label>
      @if (report()?.specialOrders?.length) {
        <div class="card stack">
          <div class="row between">
            <h2>Articoli da ordinare per una vendita</h2>
            <button class="btn btn--ghost" type="button" (click)="download(noSupplier)">
              Scarica CSV
            </button>
          </div>
          <p class="muted">
            Non sono in magazzino: arrivano dalle righe libere dei preventivi già confermati.
          </p>
          <table class="table">
            <thead>
              <tr>
                <th>Articolo</th>
                <th>Ordine</th>
                <th class="num">Costo previsto</th>
                <th class="num">Pezzi</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              @for (s of report()?.specialOrders; track s.id) {
                <tr>
                  <td>
                    {{ s.description }}
                    @if (s.code) {
                      <div class="muted">{{ s.code }}</div>
                    }
                  </td>
                  <td>{{ s.reference }}</td>
                  <td class="num">{{ s.unitCost === null ? '—' : money(s.unitCost, 'EUR') }}</td>
                  <td class="num">
                    <strong>{{ s.quantity }}</strong>
                  </td>
                  <td class="actions">
                    @if (s.status === 'OPEN') {
                      <button class="btn btn--small" type="button" (click)="mark(s, 'ORDERED')">
                        Segna ordinato
                      </button>
                    } @else {
                      <span class="badge badge--success">Ordinato</span>
                      <button
                        class="btn btn--small btn--ghost"
                        type="button"
                        (click)="mark(s, 'OPEN')"
                      >
                        Annulla
                      </button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
      @for (g of groups(); track g.supplierId) {
        <div class="card stack">
          <div class="row between">
            <h2>{{ g.supplierName }}</h2>
            <div class="row">
              <button class="btn btn--ghost" type="button" (click)="download(g)">
                Scarica CSV
              </button>
              @if (g.supplierId) {
                <button
                  class="btn btn--primary"
                  type="button"
                  [disabled]="busy() || !warehouseId"
                  (click)="createOrder(g)"
                >
                  Crea ordine
                </button>
              }
            </div>
          </div>
          <div class="scroll">
            <table class="table">
              <thead>
                <tr>
                  <th>Variante</th>
                  <th>Codice fornitore</th>
                  <th class="num">Liberi</th>
                  <th class="num">In arrivo</th>
                  <th class="num">Vendite/giorno</th>
                  <th class="num">Copertura</th>
                  <th class="num">Consegna</th>
                  <th class="num">Da ordinare</th>
                </tr>
              </thead>
              <tbody>
                @for (r of g.rows; track r.variantId) {
                  <tr>
                    <td>
                      <strong>{{ r.variantCode }}</strong>
                      <div class="muted">{{ r.title }}{{ r.label ? ' · ' + r.label : '' }}</div>
                    </td>
                    <td>{{ r.supplierCode ?? '' }}</td>
                    <td class="num">{{ r.available }}</td>
                    <td class="num">{{ r.incoming }}</td>
                    <td class="num">{{ r.dailySales | number: '1.0-2' }}</td>
                    <td class="num">
                      {{ r.coverageDays === null ? '—' : r.coverageDays + ' gg' }}
                    </td>
                    <td class="num">{{ r.leadTimeDays }} gg</td>
                    <td class="num">
                      <strong>{{ r.suggested }}</strong>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      } @empty {
        <div class="card">
          <p class="muted">Niente da riordinare: la giacenza copre le vendite previste.</p>
        </div>
      }
    </div>
  `,
  styles: `
    .between {
      justify-content: space-between;
      align-items: center;
    }
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
  `,
})
export class ReorderSection {
  private readonly api = inject(MagazzinoRiordinoService);
  private readonly ordersApi = inject(MagazzinoOrdiniAiFornitoriService);

  readonly orderCreated = output<string>();

  protected readonly report = signal<ReorderResponse | null>(null);
  protected readonly warehouses = signal<WarehouseResponse[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly money = formatMoney;
  protected readonly noSupplier: Group = {
    supplierId: null,
    supplierName: 'Senza fornitore',
    rows: [],
  };
  protected warehouseId = '';

  protected readonly groups = computed<Group[]>(() => {
    const groups = new Map<string, Group>();
    for (const row of this.report()?.rows ?? []) {
      const key = row.supplierId ?? '';
      const group = groups.get(key) ?? {
        supplierId: row.supplierId,
        supplierName: row.supplierName ?? 'Senza fornitore',
        rows: [],
      };
      group.rows.push(row);
      groups.set(key, group);
    }
    return [...groups.values()];
  });

  constructor() {
    inject(MagazzinoMagazziniService)
      .warehouseList()
      .subscribe({
        next: (list) => {
          this.warehouses.set(list.filter((w) => w.active));
          this.warehouseId = list.find((w) => w.active)?.id ?? '';
        },
      });
    this.load();
  }

  protected download(group: Group): void {
    this.api.reorderCsv({ supplierId: group.supplierId }).subscribe({
      next: (csv) => {
        const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
        const link = document.createElement('a');
        link.href = url;
        link.download = `riordino-${slug(group.supplierName)}.csv`;
        link.click();
        URL.revokeObjectURL(url);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected mark(item: SpecialOrderResponse, status: SpecialOrderResponse['status']): void {
    this.api.reorderChangeSpecialOrder({ id: item.id, body: { status } }).subscribe({
      next: (saved) =>
        this.report.update(
          (r) =>
            r && {
              ...r,
              specialOrders: r.specialOrders.map((s) => (s.id === saved.id ? saved : s)),
            },
        ),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected createOrder(group: Group): void {
    if (!group.supplierId) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.ordersApi
      .purchaseOrderFromReorder({
        body: { supplierId: group.supplierId, warehouseId: this.warehouseId },
      })
      .subscribe({
        next: (order) => {
          this.busy.set(false);
          this.orderCreated.emit(order.id);
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }

  private load(): void {
    this.api.reorderReport().subscribe({
      next: (r) => this.report.set(r),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}

function slug(text: string): string {
  return (
    text
      .toLowerCase()
      .normalize('NFD')
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/(^-|-$)/g, '') || 'fornitore'
  );
}
