import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { OrderResponse } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ORDER_STATUS_LABELS } from '@shared/util/order-status';
import { ShopState } from './shop.state';

const PAYMENT_INFO_LABELS: Record<string, string> = {
  beneficiary: 'Intestatario',
  iban: 'IBAN',
  bank: 'Banca',
  bic: 'BIC/SWIFT',
  reference: 'Causale',
};

/** Ordine dell'ospite, raggiunto con il link segreto: stato, istruzioni di pagamento e riepilogo. */
@Component({
  selector: 'app-shop-order',
  imports: [RouterLink, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (order(); as o) {
      <h1>Ordine {{ o.number }}</h1>
      <p class="status">
        Stato: <strong>{{ statusLabel(o.status) }}</strong>
      </p>
      @if (o.status === 'PENDING_PAYMENT' && infoKeys(o).length) {
        <div class="card stack">
          <h2>Come pagare: {{ o.paymentMethodName }}</h2>
          <dl>
            @for (key of infoKeys(o); track key) {
              <dt>{{ infoLabel(key) }}</dt>
              <dd>{{ o.paymentInfo[key] }}</dd>
            }
            <dt>Importo</dt>
            <dd>{{ shop.format({ amount: o.total, currency: o.currency }) }}</dd>
          </dl>
          @if (o.paymentDueAt) {
            <p>
              Paga entro il {{ date(o.paymentDueAt) }}: dopo l'ordine si annulla e gli articoli
              tornano in vendita.
            </p>
          }
        </div>
      } @else if (o.status === 'PROCESSING') {
        <p>Stiamo preparando il tuo ordine. Pagherai con {{ o.paymentMethodName }}.</p>
      }
      <div class="card stack">
        <h2>Riepilogo</h2>
        @for (line of o.lines; track line.variantId) {
          <div class="line">
            <span
              >{{ line.quantity }} × {{ line.title }}
              @if (line.label) {
                ({{ line.label }})
              }
            </span>
            <span>{{ shop.format({ amount: line.lineTotal, currency: o.currency }) }}</span>
          </div>
        }
        @if (o.deliveryMethod !== 'NONE') {
          <div class="line">
            <span>{{ o.deliveryMethod === 'PICKUP' ? 'Ritiro' : 'Spedizione' }}</span>
            <span>{{ shop.format({ amount: o.shipping, currency: o.currency }) }}</span>
          </div>
        }
        @if (o.paymentFee > 0) {
          <div class="line">
            <span>Supplemento pagamento</span>
            <span>{{ shop.format({ amount: o.paymentFee, currency: o.currency }) }}</span>
          </div>
        }
        <div class="line total">
          <span>Totale</span
          ><span>{{ shop.format({ amount: o.total, currency: o.currency }) }}</span>
        </div>
      </div>
      <div class="card stack">
        @if (o.deliveryMethod === 'PICKUP') {
          <h2>Ritiro</h2>
          <p>{{ o.pickupPointName }}<br />{{ o.pickupPointAddress }}</p>
        } @else if (o.shippingAddress; as a) {
          <h2>Spedizione ({{ o.shippingRateName }})</h2>
          <p>
            {{ o.firstName }} {{ o.lastName }}<br />{{ a.line }}<br />{{ a.postalCode }}
            {{ a.city }} {{ a.province }} · {{ a.country }}
          </p>
        }
        @if (o.invoice) {
          <p class="muted">Fattura richiesta a nome di {{ o.invoice.name }}.</p>
        }
      </div>
      <p class="muted">Conserva questo link per seguire il tuo ordine.</p>
    }
    <p><a [routerLink]="shop.base">Torna al negozio</a></p>
  `,
  styles: `
    .line {
      display: flex;
      justify-content: space-between;
      gap: 1rem;
    }
    .total {
      font-weight: 700;
      font-size: 1.2rem;
    }
    dl {
      display: grid;
      grid-template-columns: max-content 1fr;
      gap: 0.3rem 1rem;
    }
    dt {
      font-weight: 600;
    }
    dd {
      margin: 0;
    }
    .muted {
      opacity: 0.7;
    }
    .card {
      margin-bottom: 1rem;
    }
  `,
})
export class ShopOrderPage {
  protected readonly shop = inject(ShopState);
  private readonly api = inject(NegozioOnlineService);

  readonly token = input.required<string>();
  protected readonly order = signal<OrderResponse | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    effect(() => {
      this.api.publicShopOrder({ token: this.token() }).subscribe({
        next: (order) => this.order.set(order),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
    });
  }

  protected statusLabel(status: OrderResponse['status']): string {
    return ORDER_STATUS_LABELS[status];
  }

  protected infoKeys(order: OrderResponse): string[] {
    return Object.keys(order.paymentInfo);
  }

  protected infoLabel(key: string): string {
    return PAYMENT_INFO_LABELS[key] ?? key;
  }

  protected date(iso: string): string {
    return new Intl.DateTimeFormat(this.shop.language() ?? 'it', { dateStyle: 'long' }).format(
      new Date(iso),
    );
  }
}
