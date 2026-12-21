import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { OrderPageResponse, OrderResponse, OrderSummaryResponse } from '@core/api/generated/models';
import { NegozioOnlineOrdiniESpedizioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ORDER_STATUS_LABELS } from '@shared/util/order-status';

type Status = OrderSummaryResponse['status'];

/**
 * Ordini del negozio: elenco filtrabile, dettaglio, incasso del bonifico e annullo. Cambi di stato,
 * spedizioni e resi arrivano con la fase successiva.
 */
@Component({
  selector: 'app-orders-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Ordini</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <form class="filters" (ngSubmit)="load(0)">
        <input name="q" placeholder="Numero, email o cognome" [(ngModel)]="q" />
        <select name="status" [(ngModel)]="status" (ngModelChange)="load(0)">
          <option value="">Tutti gli stati</option>
          @for (s of statuses; track s) {
            <option [value]="s">{{ label(s) }}</option>
          }
        </select>
        <button class="btn btn--ghost" type="submit">Cerca</button>
      </form>
      <table class="table">
        <thead>
          <tr>
            <th>Numero</th>
            <th>Data</th>
            <th>Cliente</th>
            <th>Totale</th>
            <th>Pagamento</th>
            <th>Stato</th>
          </tr>
        </thead>
        <tbody>
          @for (o of page()?.items ?? []; track o.id) {
            <tr class="clickable" (click)="open(o)">
              <td>
                <strong>{{ o.number }}</strong>
                @if (o.invoiceRequested) {
                  <span class="badge">Fattura</span>
                }
              </td>
              <td>{{ date(o.placedAt) }}</td>
              <td>
                {{ o.customerName }}<br /><span class="muted">{{ o.email }}</span>
              </td>
              <td>{{ money(o.total, o.currency) }}</td>
              <td>{{ o.paymentMethod }}</td>
              <td>{{ label(o.status) }}</td>
            </tr>
          } @empty {
            <tr>
              <td colspan="6">Nessun ordine.</td>
            </tr>
          }
        </tbody>
      </table>
      @if (page(); as p) {
        @if (p.total > p.size) {
          <div class="pager">
            <button
              class="btn btn--small"
              type="button"
              [disabled]="p.page === 0"
              (click)="load(p.page - 1)"
            >
              Precedenti
            </button>
            <span>Pagina {{ p.page + 1 }}</span>
            <button
              class="btn btn--small"
              type="button"
              [disabled]="(p.page + 1) * p.size >= p.total"
              (click)="load(p.page + 1)"
            >
              Successivi
            </button>
          </div>
        }
      }
    </div>

    @if (selected(); as o) {
      <div class="card stack detail">
        <div class="page-header">
          <h2>Ordine {{ o.number }} · {{ label(o.status) }}</h2>
          <button class="btn btn--ghost btn--small" type="button" (click)="selected.set(null)">
            Chiudi
          </button>
        </div>
        <p>
          {{ o.firstName }} {{ o.lastName }} · {{ o.email }}
          @if (o.phone) {
            · {{ o.phone }}
          }
        </p>
        <table class="table">
          <tbody>
            @for (l of o.lines; track l.variantId) {
              <tr>
                <td>{{ l.quantity }} × {{ l.title }} {{ l.label ? '(' + l.label + ')' : '' }}</td>
                <td class="muted">{{ l.variantCode }} · IVA {{ l.vatRate }}%</td>
                <td>{{ money(l.lineTotal, o.currency) }}</td>
              </tr>
            }
            <tr>
              <td colspan="2">
                {{
                  o.deliveryMethod === 'PICKUP'
                    ? 'Ritiro: ' + o.pickupPointName
                    : o.deliveryMethod === 'SHIPPING'
                      ? 'Spedizione: ' + o.shippingRateName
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
          </tbody>
        </table>
        @if (o.shippingAddress; as a) {
          <p>
            Spedire a: {{ a.line }}, {{ a.postalCode }} {{ a.city }} {{ a.province }} ({{
              a.country
            }})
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
          @if (o.paymentDueAt) {
            · da ricevere entro il {{ date(o.paymentDueAt) }}, poi l'ordine si annulla da solo
          }
          @if (o.paidAt) {
            · incassato il {{ date(o.paidAt) }}
          }
        </p>
        @if (o.status === 'PENDING_PAYMENT') {
          <div class="actions">
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy()"
              (click)="markPaid(o)"
            >
              Pagamento ricevuto
            </button>
            <button class="btn btn--ghost" type="button" [disabled]="busy()" (click)="cancel(o)">
              Annulla ordine
            </button>
          </div>
        }
      </div>
    }
  `,
  styles: `
    .filters {
      display: flex;
      gap: 0.6rem;
      flex-wrap: wrap;
    }
    .clickable {
      cursor: pointer;
    }
    .pager {
      display: flex;
      gap: 1rem;
      align-items: center;
      justify-content: center;
    }
    .muted {
      opacity: 0.7;
    }
    .detail {
      margin-top: 1rem;
    }
  `,
})
export class OrdersSection implements OnInit {
  private readonly api = inject(NegozioOnlineOrdiniESpedizioniService);

  protected readonly page = signal<OrderPageResponse | null>(null);
  protected readonly selected = signal<OrderResponse | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly statuses = Object.keys(ORDER_STATUS_LABELS) as Status[];
  protected q = '';
  protected status: Status | '' = '';

  ngOnInit(): void {
    this.load(0);
  }

  protected label(status: Status): string {
    return ORDER_STATUS_LABELS[status];
  }

  protected money(amount: number, currency: string): string {
    return new Intl.NumberFormat('it', { style: 'currency', currency }).format(amount);
  }

  protected date(iso: string): string {
    return new Intl.DateTimeFormat('it', { dateStyle: 'short', timeStyle: 'short' }).format(
      new Date(iso),
    );
  }

  protected load(page: number): void {
    this.api
      .shopOrderAdminOrders({
        q: this.q || undefined,
        status: this.status || undefined,
        page,
        size: 20,
      })
      .subscribe({
        next: (result) => this.page.set(result),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }

  protected open(order: OrderSummaryResponse): void {
    this.api.shopOrderAdminOrder({ id: order.id }).subscribe({
      next: (detail) => this.selected.set(detail),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected markPaid(order: OrderResponse): void {
    this.act(this.api.shopOrderAdminMarkPaid({ id: order.id }));
  }

  protected cancel(order: OrderResponse): void {
    this.act(this.api.shopOrderAdminCancel({ id: order.id }));
  }

  private act(
    request: ReturnType<NegozioOnlineOrdiniESpedizioniService['shopOrderAdminCancel']>,
  ): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.selected.set(updated);
        this.load(this.page()?.page ?? 0);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
