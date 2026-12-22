import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { OrderManagementResponse, OrderSerialResponse } from '@core/api/generated/models';
import {
  NegozioOnlineEvasioneEResiService,
  NegozioOnlineOrdiniESpedizioniService,
} from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime, formatMoney } from '@shared/util/format';
import { ORDER_STATUS_LABELS } from '@shared/util/order-status';
import { RETURN_STATUS_LABELS } from '@shared/util/return-status';
import { Observable, switchMap } from 'rxjs';
import { OrderBilling } from './order-billing';
import { OrderCompletion } from './order-completion';

/** Dettaglio di un ordine: dati, avanzamento, spedizione, numeri di serie, rimborsi e storico. */
@Component({
  selector: 'app-order-detail',
  imports: [FormsModule, Alert, OrderBilling, OrderCompletion],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (data(); as d) {
      @let o = d.order;
      <div class="card stack">
        <div class="page-header">
          <h2>Ordine {{ o.number }} · {{ statusLabel() }}</h2>
          <button class="btn btn--ghost btn--small" type="button" (click)="closed.emit()">
            Chiudi
          </button>
        </div>
        @if (o.marketplace; as m) {
          <p>
            <span class="badge">{{ m.name }}</span> Ordine {{ m.orderId }} su {{ m.name }}. Al
            cliente scrive {{ m.name }}; spedizioni e annullamenti fatti lì arrivano qui da soli,
            non il contrario.
            @if (m.code === 'MARKETPLACE_AMAZON') {
              I rimborsi fatti su Amazon vanno registrati anche qui.
            }
          </p>
        }
        <p>
          {{ (o.firstName + ' ' + o.lastName).trim() || 'Cliente non comunicato' }}
          @if (o.email) {
            · {{ o.email }}
          }
          @if (o.phone) {
            · {{ o.phone }}
          }
        </p>
        <table class="table">
          <tbody>
            @for (l of o.lines; track $index) {
              <tr>
                <td>{{ l.quantity }} × {{ l.title }} {{ l.label ? '(' + l.label + ')' : '' }}</td>
                <td class="muted">
                  {{ l.variantCode ? l.variantCode + ' · ' : '' }}IVA {{ l.vatRate }}%
                </td>
                <td>{{ money(l.lineTotal, o.currency) }}</td>
              </tr>
            }
            @if (o.discountTotal > 0) {
              <tr>
                <td colspan="2">Sconti {{ o.discountCode ? '(' + o.discountCode + ')' : '' }}</td>
                <td>−{{ money(o.discountTotal, o.currency) }}</td>
              </tr>
            }
            <tr>
              <td colspan="2">
                {{
                  o.deliveryMethod === 'PICKUP'
                    ? 'Ritiro: ' + o.pickupPointName
                    : o.deliveryMethod === 'SHIPPING'
                      ? 'Spedizione' + (o.shippingRateName ? ': ' + o.shippingRateName : '')
                      : 'Nessuna consegna'
                }}
                @if (o.shipments > 1) {
                  ({{ o.shipments }} pacchi)
                }
              </td>
              <td>{{ money(o.shipping, o.currency) }}</td>
            </tr>
            @if (o.paymentFee > 0) {
              <tr>
                <td colspan="2">Supplemento {{ o.paymentMethodName }}</td>
                <td>{{ money(o.paymentFee, o.currency) }}</td>
              </tr>
            }
            <tr>
              <td colspan="2"><strong>Totale</strong> (IVA {{ money(o.vatTotal, o.currency) }})</td>
              <td>
                <strong>{{ money(o.total, o.currency) }}</strong>
              </td>
            </tr>
            @if (o.refundedTotal > 0) {
              <tr>
                <td colspan="2">Rimborsato</td>
                <td>−{{ money(o.refundedTotal, o.currency) }}</td>
              </tr>
            }
          </tbody>
        </table>
        @if (o.shippingAddress; as a) {
          <p>
            Spedire a: {{ a.line || 'indirizzo non comunicato' }}, {{ a.postalCode }} {{ a.city }}
            {{ a.province }} ({{ a.country }})
          </p>
        }
        @if (o.invoice; as inv) {
          <p>
            Fattura a {{ inv.name }} · {{ inv.vatId ? 'P.IVA ' + inv.vatId : 'CF ' + inv.taxCode }}
            @if (inv.sdiCode) {
              · SDI {{ inv.sdiCode }}
            }
            @if (inv.pec) {
              · PEC {{ inv.pec }}
            }
          </p>
        }
        @if (o.note) {
          <p>Note del cliente: {{ o.note }}</p>
        }
        <p class="muted">
          Pagamento: {{ o.paymentMethodName }}
          @if (o.paidAt) {
            · incassato il {{ date(o.paidAt) }}
          } @else if (o.paymentDueAt) {
            · da ricevere entro il {{ date(o.paymentDueAt) }}, poi l'ordine si annulla da solo
          } @else if (o.marketplace) {
            · {{ d.gaps?.paid ? 'incassato da ' + o.marketplace.name : 'non ancora confermato' }}
          } @else if (d.awaitingCollection) {
            · da incassare alla consegna
          }
        </p>
        @for (p of o.parcels; track $index) {
          <p class="muted">
            Collo {{ $index + 1 }} spedito il {{ date(p.shippedAt) }}
            {{ p.carrier ? 'con ' + p.carrier : '' }}
            @if (p.trackingUrl) {
              ·
              <a [href]="p.trackingUrl" target="_blank" rel="noopener">{{
                p.trackingNumber ?? 'segui il pacco'
              }}</a>
            } @else if (p.trackingNumber) {
              · {{ p.trackingNumber }}
            }
          </p>
        }

        <div class="actions">
          @if (o.status === 'PENDING_PAYMENT' && d.gaps?.billable !== false) {
            <button class="btn btn--primary" type="button" [disabled]="busy()" (click)="markPaid()">
              Pagamento ricevuto
            </button>
          }
          @if (o.status === 'PAID') {
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy()"
              (click)="advance('START_PROCESSING')"
            >
              Metti in preparazione
            </button>
          }
          @if (toPrepare() && o.deliveryMethod === 'PICKUP') {
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy()"
              (click)="advance('READY_FOR_PICKUP')"
            >
              Pronto al ritiro
            </button>
          }
          @if (canDeliver()) {
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy()"
              (click)="advance('DELIVERED')"
            >
              {{
                d.awaitingCollection
                  ? 'Consegnato e pagato'
                  : o.deliveryMethod === 'PICKUP'
                    ? 'Ritirato'
                    : 'Consegnato'
              }}
            </button>
          }
          @if (o.status === 'DELIVERED' && d.awaitingCollection) {
            <button class="btn btn--primary" type="button" [disabled]="busy()" (click)="markPaid()">
              Pagamento ricevuto
            </button>
          }
          @if (canCancel()) {
            <button class="btn btn--ghost" type="button" [disabled]="busy()" (click)="cancel()">
              {{ confirmCancel() ? 'Conferma annullo' : 'Annulla ordine' }}
            </button>
          }
        </div>
        @if (confirmCancel()) {
          <p class="warn">
            La merce torna disponibile.
            @if (d.refundable > 0) {
              {{ money(d.refundable, o.currency) }} vengono rimborsati
              {{
                d.automaticRefund
                  ? 'con ' + o.paymentMethodName
                  : 'e il versamento al cliente lo fai tu'
              }}.
            }
          </p>
        }
      </div>

      @if (o.marketplace && o.status !== 'CANCELLED') {
        <app-order-completion [management]="d" (completed)="completed($event)" />
      }
      @if (o.paidAt && seesInvoices) {
        <app-order-billing [order]="o" />
      }

      @if (canShip()) {
        <form class="card stack" (ngSubmit)="ship()">
          <h3>{{ o.parcels.length ? 'Aggiungi un collo' : 'Spedisci' }}</h3>
          <div class="row">
            <label class="field"
              >Corriere <input name="carrier" maxlength="100" [(ngModel)]="shipment.carrier"
            /></label>
            <label class="field"
              >Numero di spedizione
              <input name="tracking" maxlength="100" [(ngModel)]="shipment.trackingNumber"
            /></label>
            <label class="field"
              >Link per seguirla
              <input
                name="trackingUrl"
                type="url"
                placeholder="https://"
                [(ngModel)]="shipment.trackingUrl"
            /></label>
          </div>
          <div class="actions">
            <button class="btn btn--primary" type="submit" [disabled]="busy()">
              Segna come spedito
            </button>
          </div>
        </form>
      }

      @if (d.serials.length) {
        <div class="card stack">
          <h3>Numeri di serie</h3>
          @for (s of d.serials; track s.serial) {
            <div class="row">
              <span
                >{{ s.title }}: <strong>{{ s.serial }}</strong> ({{ s.warehouseName }})</span
              >
              @if (s.alternatives.length) {
                <select
                  [name]="'serial-' + s.serial"
                  [attr.aria-label]="'Cambia il pezzo ' + s.serial"
                  [ngModel]="''"
                  (ngModelChange)="swap(s, $event)"
                >
                  <option value="">Cambia pezzo…</option>
                  @for (other of s.alternatives; track other) {
                    <option [value]="other">{{ other }}</option>
                  }
                </select>
              }
            </div>
          }
        </div>
      }

      @if (d.customStatuses.length) {
        <div class="card stack">
          <label class="field"
            >Stato dell'azienda
            <select
              name="customStatus"
              [ngModel]="d.customStatusId ?? ''"
              (ngModelChange)="setCustomStatus($event)"
            >
              <option value="">{{ label(o.status) }}</option>
              @for (s of d.customStatuses; track s.id) {
                <option [value]="s.id">{{ s.name }}</option>
              }
            </select>
          </label>
        </div>
      }

      @if (d.refundable > 0 || d.refunds.length) {
        <div class="card stack">
          <h3>Rimborsi</h3>
          @for (r of d.refunds; track r.id) {
            <p>
              {{ money(r.amount, o.currency) }} il {{ date(r.refundedAt) }}
              {{ r.reason ? '· ' + r.reason : '' }}
              <span class="muted">{{
                r.provider ? 'con ' + r.provider : 'versamento a cura dell’azienda'
              }}</span>
            </p>
          }
          @if (d.refundable > 0) {
            <form class="row" (ngSubmit)="refund()">
              <label class="field"
                >Importo (fino a {{ money(d.refundable, o.currency) }})
                <input
                  name="amount"
                  type="number"
                  min="0.01"
                  step="0.01"
                  required
                  [max]="d.refundable"
                  [(ngModel)]="refundAmount"
              /></label>
              <label class="field"
                >Motivo <input name="reason" maxlength="500" [(ngModel)]="refundReason"
              /></label>
              <button
                class="btn btn--ghost"
                type="submit"
                [disabled]="busy() || !refundAmount || refundAmount > d.refundable"
              >
                Rimborsa
              </button>
            </form>
            <p class="muted">
              {{
                d.automaticRefund
                  ? 'I soldi tornano al cliente con ' + o.paymentMethodName + '.'
                  : 'Il rimborso viene solo registrato: il versamento al cliente lo fai tu.'
              }}
            </p>
          }
        </div>
      }

      @if (d.returns.length) {
        <div class="card stack">
          <h3>Resi</h3>
          @for (r of d.returns; track r.id) {
            <p>{{ r.number }} · {{ returnLabel(r.status) }} · {{ r.reason }}</p>
          }
          <p class="muted">Si gestiscono nella scheda Resi.</p>
        </div>
      }

      <div class="card stack">
        <h3>Storico</h3>
        <ul class="history">
          <li>{{ date(o.placedAt) }} · Ordine ricevuto</li>
          @for (h of d.history; track $index) {
            <li>{{ date(h.occurredAt) }} · {{ h.description }}</li>
          }
        </ul>
        <form class="row" (ngSubmit)="addNote()">
          <label class="field"
            >Nota interna <input name="note" maxlength="1000" [(ngModel)]="note"
          /></label>
          <button class="btn btn--ghost" type="submit" [disabled]="busy() || !note.trim()">
            Aggiungi
          </button>
        </form>
      </div>
    }
  `,
  styles: `
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.6rem;
    }
    .warn {
      color: var(--color-danger);
    }
    .card + .card,
    .card + form {
      margin-top: 1rem;
    }
    .history {
      margin: 0;
      padding-left: 1.2rem;
    }
  `,
})
export class OrderDetail {
  private readonly orders = inject(NegozioOnlineOrdiniESpedizioniService);
  private readonly api = inject(NegozioOnlineEvasioneEResiService);
  protected readonly seesInvoices = inject(AuthSession).can('INVOICES_READ');

  readonly orderId = input.required<string>();
  readonly closed = output();
  /** L'ordine e' cambiato: l'elenco va riletto. */
  readonly changed = output();

  protected readonly data = signal<OrderManagementResponse | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly confirmCancel = signal(false);
  protected readonly money = formatMoney;
  protected readonly date = formatDateTime;
  protected shipment = { carrier: '', trackingNumber: '', trackingUrl: '' };
  protected refundAmount: number | null = null;
  protected refundReason = '';
  protected note = '';

  private readonly status = computed(() => this.data()?.order.status);
  protected readonly toPrepare = computed(
    () => this.status() === 'PAID' || this.status() === 'PROCESSING',
  );
  protected readonly canShip = computed(
    () =>
      this.data()?.order.deliveryMethod === 'SHIPPING' &&
      (this.toPrepare() || this.status() === 'SHIPPED'),
  );
  protected readonly canDeliver = computed(
    () =>
      this.status() === 'SHIPPED' ||
      this.status() === 'READY_FOR_PICKUP' ||
      (this.data()?.order.deliveryMethod === 'NONE' && this.toPrepare()),
  );
  protected readonly canCancel = computed(
    () =>
      this.toPrepare() ||
      this.status() === 'PENDING_PAYMENT' ||
      this.status() === 'READY_FOR_PICKUP',
  );
  protected readonly statusLabel = computed(() => {
    const d = this.data();
    const custom = d?.customStatuses.find((s) => s.id === d.customStatusId);
    // Il marketplace ha già incassato: ciò che manca sono i dati, non il pagamento.
    if (d?.gaps?.paid && !d.gaps.billable) {
      return 'Da completare';
    }
    return custom?.name ?? (d ? ORDER_STATUS_LABELS[d.order.status] : '');
  });

  constructor() {
    effect(() => {
      const id = this.orderId();
      untracked(() => {
        this.data.set(null);
        this.confirmCancel.set(false);
        this.run(this.api.shopFulfillmentOrder({ id }), false);
      });
    });
  }

  protected label(status: OrderManagementResponse['order']['status']): string {
    return ORDER_STATUS_LABELS[status];
  }

  protected returnLabel(status: OrderManagementResponse['returns'][number]['status']): string {
    return RETURN_STATUS_LABELS[status];
  }

  /** I dati mancanti sono stati salvati: l'ordine puo' essere andato avanti da solo. */
  protected completed(data: OrderManagementResponse): void {
    this.data.set(data);
    this.changed.emit();
  }

  protected markPaid(): void {
    this.run(this.orders.shopOrderAdminMarkPaid({ id: this.orderId() }).pipe(this.reread()));
  }

  /** Annullare rimborsa e libera la merce: serve un secondo clic. */
  protected cancel(): void {
    if (!this.confirmCancel()) {
      this.confirmCancel.set(true);
      return;
    }
    this.run(this.orders.shopOrderAdminCancel({ id: this.orderId() }).pipe(this.reread()));
  }

  protected advance(step: 'START_PROCESSING' | 'READY_FOR_PICKUP' | 'DELIVERED'): void {
    const paymentReceived = step === 'DELIVERED' && !!this.data()?.awaitingCollection;
    this.run(
      this.api.shopFulfillmentAdvance({ id: this.orderId(), body: { step, paymentReceived } }),
    );
  }

  protected ship(): void {
    this.run(
      this.api.shopFulfillmentShip({
        id: this.orderId(),
        body: {
          carrier: this.shipment.carrier || undefined,
          trackingNumber: this.shipment.trackingNumber || undefined,
          trackingUrl: this.shipment.trackingUrl || undefined,
        },
      }),
    );
  }

  protected swap(serial: OrderSerialResponse, replacement: string): void {
    if (replacement) {
      this.run(
        this.api.shopFulfillmentSwapSerial({
          id: this.orderId(),
          body: { variantId: serial.variantId, current: serial.serial, replacement },
        }),
      );
    }
  }

  protected setCustomStatus(statusId: string): void {
    this.run(
      this.api.shopFulfillmentCustomStatus({
        id: this.orderId(),
        body: { statusId: statusId || undefined },
      }),
    );
  }

  protected refund(): void {
    if (this.refundAmount) {
      this.run(
        this.api.shopFulfillmentRefund({
          id: this.orderId(),
          body: { amount: this.refundAmount, reason: this.refundReason || undefined },
        }),
      );
    }
  }

  protected addNote(): void {
    this.run(
      this.api.shopFulfillmentNote({ id: this.orderId(), body: { note: this.note.trim() } }),
    );
  }

  private reread() {
    return switchMap(() => this.api.shopFulfillmentOrder({ id: this.orderId() }));
  }

  private run(request: Observable<OrderManagementResponse>, change = true): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (data) => {
        this.busy.set(false);
        this.data.set(data);
        this.confirmCancel.set(false);
        this.shipment = { carrier: '', trackingNumber: '', trackingUrl: '' };
        this.refundAmount = null;
        this.refundReason = '';
        this.note = '';
        if (change) {
          this.changed.emit();
        }
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
