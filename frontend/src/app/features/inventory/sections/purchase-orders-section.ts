import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  PurchaseOrderLineResponse,
  PurchaseOrderResponse,
  ReceiptLineRequest,
  SupplierItemResponse,
  SupplierResponse,
  WarehouseResponse,
} from '@core/api/generated/models';
import {
  MagazzinoFornitoriService,
  MagazzinoMagazziniService,
  MagazzinoOrdiniAiFornitoriService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Observable } from 'rxjs';
import { PURCHASE_ORDER_STATUS_LABELS } from './labels';

interface ArrivalDraft {
  quantity: number | null;
  lotCode: string;
  expiresOn: string;
  serials: string;
}

/** Ordini ai fornitori: bozza, invio, carico della merce arrivata (anche parziale). */
@Component({
  selector: 'app-purchase-orders-section',
  imports: [FormsModule, Alert, DatePipe, DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="card stack">
        <h2>Ordini ai fornitori</h2>
        <table class="table">
          <thead>
            <tr>
              <th>Numero</th>
              <th>Data</th>
              <th>Fornitore</th>
              <th>Arrivo in</th>
              <th>Stato</th>
              <th class="num">Totale</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (o of orders(); track o.id) {
              <tr [class.selected]="selected()?.id === o.id">
                <td>
                  <strong>{{ o.number }}</strong>
                </td>
                <td>{{ o.createdAt | date: 'dd/MM/yyyy' }}</td>
                <td>{{ o.supplierName }}</td>
                <td>{{ o.warehouseName }}</td>
                <td>{{ statusLabels[o.status] }}</td>
                <td class="num">€ {{ o.total | number: '1.2-2' }}</td>
                <td class="actions">
                  <button class="btn btn--small btn--ghost" type="button" (click)="open(o)">
                    Apri
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="7" class="muted">
                  Nessun ordine. Crealo dal Riordino o con "Nuovo ordine".
                </td>
              </tr>
            }
          </tbody>
        </table>
        <form class="row" (ngSubmit)="startNew()">
          <label class="field">
            Nuovo ordine a
            <select name="supplier" required [(ngModel)]="newSupplierId">
              @for (s of suppliers(); track s.id) {
                <option [value]="s.id">{{ s.name }}</option>
              }
            </select>
          </label>
          <label class="field">
            Arrivo in
            <select name="warehouse" required [(ngModel)]="newWarehouseId">
              @for (w of warehouses(); track w.id) {
                <option [value]="w.id">{{ w.name }}</option>
              }
            </select>
          </label>
          <button
            class="btn btn--ghost"
            type="submit"
            [disabled]="!newSupplierId || !newWarehouseId"
          >
            Nuovo ordine
          </button>
        </form>
        @if (newItems(); as items) {
          <table class="table">
            <thead>
              <tr>
                <th>Articolo del fornitore</th>
                <th class="num">Prezzo</th>
                <th class="num">Quantità</th>
              </tr>
            </thead>
            <tbody>
              @for (i of items; track i.id) {
                <tr>
                  <td>
                    <strong>{{ i.variantCode }}</strong>
                    <span class="muted"> {{ i.supplierCode ?? '' }} · {{ i.title }}</span>
                  </td>
                  <td class="num">{{ i.purchasePrice === null ? '' : '€ ' + i.purchasePrice }}</td>
                  <td class="num">
                    <input
                      class="narrow"
                      type="number"
                      min="0"
                      [attr.aria-label]="'Quantità di ' + i.variantCode"
                      [(ngModel)]="newQuantities[i.variantId]"
                    />
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="3" class="muted">
                    Il fornitore non ha articoli: aggiungili nella scheda Fornitori.
                  </td>
                </tr>
              }
            </tbody>
          </table>
          @if (items.length) {
            <div>
              <button
                class="btn btn--primary"
                type="button"
                [disabled]="busy()"
                (click)="createNew()"
              >
                Crea bozza
              </button>
            </div>
          }
        }
      </div>

      @if (selected(); as o) {
        <div class="card stack">
          <div class="row between">
            <h2>{{ o.number }} · {{ o.supplierName }}</h2>
            <div class="row">
              @if (o.status === 'DRAFT') {
                <button
                  class="btn btn--primary"
                  type="button"
                  [disabled]="busy()"
                  (click)="send(o)"
                >
                  Segna come inviato
                </button>
              }
              @if (o.status !== 'RECEIVED' && o.status !== 'CANCELLED') {
                <button
                  class="btn btn--danger"
                  type="button"
                  [disabled]="busy()"
                  (click)="cancel(o)"
                >
                  Annulla ordine
                </button>
              }
            </div>
          </div>
          <p class="muted">
            {{ statusLabels[o.status] }} · arrivo in {{ o.warehouseName }}
            @if (o.supplierEmail) {
              ·
              <a [href]="'mailto:' + o.supplierEmail + '?subject=Ordine ' + o.number">
                {{ o.supplierEmail }}
              </a>
            }
          </p>
          <div class="scroll">
            <table class="table">
              <thead>
                <tr>
                  <th>Variante</th>
                  <th>Codice fornitore</th>
                  <th class="num">Ordinati</th>
                  <th class="num">Arrivati</th>
                  <th class="num">Costo</th>
                  @if (receivable(o)) {
                    <th>Arrivati ora</th>
                  }
                </tr>
              </thead>
              <tbody>
                @for (l of o.lines; track l.id) {
                  <tr>
                    <td>
                      <strong>{{ l.variantCode }}</strong>
                      <div class="muted">{{ l.title }}{{ l.label ? ' · ' + l.label : '' }}</div>
                    </td>
                    <td>{{ l.supplierCode ?? '' }}</td>
                    <td class="num">{{ l.quantity }}</td>
                    <td class="num">{{ l.receivedQuantity }}</td>
                    <td class="num">{{ l.unitCost === null ? '' : '€ ' + l.unitCost }}</td>
                    @if (receivable(o)) {
                      <td>
                        @if (l.receivedQuantity < l.quantity) {
                          <div class="arrival">
                            <input
                              class="narrow"
                              type="number"
                              min="0"
                              [max]="l.quantity - l.receivedQuantity"
                              [attr.aria-label]="'Arrivati ora di ' + l.variantCode"
                              [(ngModel)]="arrivals[l.id].quantity"
                            />
                            @if (l.trackLots) {
                              <input
                                placeholder="Lotto"
                                aria-label="Lotto"
                                [(ngModel)]="arrivals[l.id].lotCode"
                              />
                            }
                            @if (l.trackExpiry) {
                              <input
                                type="date"
                                aria-label="Scadenza"
                                [(ngModel)]="arrivals[l.id].expiresOn"
                              />
                            }
                            @if (l.trackSerials) {
                              <textarea
                                rows="2"
                                placeholder="Numeri di serie, uno per riga"
                                aria-label="Numeri di serie"
                                [(ngModel)]="arrivals[l.id].serials"
                              ></textarea>
                            }
                          </div>
                        }
                      </td>
                    }
                  </tr>
                }
              </tbody>
            </table>
          </div>
          @if (receivable(o)) {
            <div>
              <button
                class="btn btn--primary"
                type="button"
                [disabled]="busy()"
                (click)="receive(o)"
              >
                Carica in magazzino
              </button>
            </div>
          }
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
    .actions {
      text-align: right;
    }
    .narrow {
      width: 5.5rem;
    }
    .arrival {
      display: flex;
      flex-wrap: wrap;
      gap: 0.35rem;
    }
    .selected td {
      background: var(--color-surface-alt, rgba(79, 70, 229, 0.06));
    }
  `,
})
export class PurchaseOrdersSection {
  private readonly api = inject(MagazzinoOrdiniAiFornitoriService);
  private readonly suppliersApi = inject(MagazzinoFornitoriService);

  /** Ordine da aprire subito, es. appena creato dal riordino. */
  readonly openId = input<string | null>(null);

  protected readonly statusLabels = PURCHASE_ORDER_STATUS_LABELS;
  protected readonly orders = signal<PurchaseOrderResponse[]>([]);
  protected readonly suppliers = signal<SupplierResponse[]>([]);
  protected readonly warehouses = signal<WarehouseResponse[]>([]);
  protected readonly selected = signal<PurchaseOrderResponse | null>(null);
  protected readonly newItems = signal<SupplierItemResponse[] | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected arrivals: Record<string, ArrivalDraft> = {};
  protected newSupplierId = '';
  protected newWarehouseId = '';
  protected newQuantities: Record<string, number | null> = {};

  constructor() {
    this.suppliersApi.supplierList().subscribe({
      next: (list) => this.suppliers.set(list.filter((s) => s.active)),
    });
    inject(MagazzinoMagazziniService)
      .warehouseList()
      .subscribe({ next: (list) => this.warehouses.set(list.filter((w) => w.active)) });
    this.load();
  }

  protected receivable(o: PurchaseOrderResponse): boolean {
    return o.status === 'SENT' || o.status === 'PARTIAL';
  }

  protected open(o: PurchaseOrderResponse): void {
    this.arrivals = Object.fromEntries(
      o.lines.map((l) => [l.id, { quantity: missing(l), lotCode: '', expiresOn: '', serials: '' }]),
    );
    this.selected.set(o);
  }

  protected startNew(): void {
    this.suppliersApi.supplierItems({ supplierId: this.newSupplierId }).subscribe({
      next: (items) => {
        this.newQuantities = {};
        this.newItems.set(items);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected createNew(): void {
    const lines = (this.newItems() ?? [])
      .filter((i) => (this.newQuantities[i.variantId] ?? 0) > 0)
      .map((i) => ({ variantId: i.variantId, quantity: this.newQuantities[i.variantId] ?? 0 }));
    if (!lines.length) {
      this.error.set('Indica almeno una quantità.');
      return;
    }
    this.run(
      this.api.purchaseOrderCreate({
        body: { supplierId: this.newSupplierId, warehouseId: this.newWarehouseId, lines },
      }),
      'Bozza creata.',
    );
    this.newItems.set(null);
  }

  protected send(o: PurchaseOrderResponse): void {
    this.run(this.api.purchaseOrderSend({ id: o.id }), 'Ordine segnato come inviato.');
  }

  protected cancel(o: PurchaseOrderResponse): void {
    this.run(this.api.purchaseOrderCancel({ id: o.id }), 'Ordine annullato.');
  }

  protected receive(o: PurchaseOrderResponse): void {
    const lines: ReceiptLineRequest[] = o.lines
      .filter((l) => (this.arrivals[l.id]?.quantity ?? 0) > 0)
      .map((l) => {
        const a = this.arrivals[l.id];
        return {
          lineId: l.id,
          quantity: a.quantity ?? 0,
          lotCode: a.lotCode.trim() || undefined,
          expiresOn: a.expiresOn || undefined,
          serials: a.serials
            .split('\n')
            .map((s) => s.trim())
            .filter((s) => s),
        };
      });
    if (!lines.length) {
      this.error.set('Indica quanti pezzi sono arrivati.');
      return;
    }
    this.run(
      this.api.purchaseOrderReceive({ id: o.id, body: { lines } }),
      'Merce caricata in magazzino.',
    );
  }

  private run(call: Observable<PurchaseOrderResponse>, notice: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    call.subscribe({
      next: (order) => {
        this.busy.set(false);
        this.notice.set(notice);
        this.open(order);
        this.load();
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private load(): void {
    this.api.purchaseOrderList().subscribe({
      next: (list) => {
        this.orders.set(list);
        const id = this.openId();
        const wanted = id && !this.selected() ? list.find((o) => o.id === id) : undefined;
        if (wanted) {
          this.open(wanted);
        }
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}

function missing(line: PurchaseOrderLineResponse): number {
  return Math.max(line.quantity - line.receivedQuantity, 0);
}
