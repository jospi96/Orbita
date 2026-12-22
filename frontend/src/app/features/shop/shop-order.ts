import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  effect,
  inject,
  input,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { OrderResponse } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ORDER_STATUS_LABELS } from '@shared/util/order-status';
import {
  ONLINE_PAYMENT_METHODS,
  PaymentAction,
  Stripe,
  StripeElement,
  StripeElements,
  forgetPaymentAction,
  loadPaymentAction,
  loadStripe,
} from './online-payment';
import { ShopDocuments } from './shop-documents';
import { ShopOrderReviews } from './shop-order-reviews';
import { ShopReturns } from './shop-returns';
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
  imports: [RouterLink, Alert, ShopDocuments, ShopOrderReviews, ShopReturns],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (order(); as o) {
      <h1>Ordine {{ o.number }}</h1>
      <p class="status">
        Stato: <strong>{{ o.statusName ?? statusLabel(o.status) }}</strong>
      </p>
      @if (o.status === 'PENDING_PAYMENT' && online(o)) {
        <div class="card stack">
          <h2>Completa il pagamento: {{ o.paymentMethodName }}</h2>
          @if (action()?.['provider'] === 'stripe') {
            <div #stripeHost></div>
            <button class="btn btn--primary" type="button" [disabled]="busy()" (click)="pay()">
              Paga {{ shop.format({ amount: o.total, currency: o.currency }) }}
            </button>
          } @else if (action()?.['provider'] === 'paypal') {
            <p>Il pagamento con PayPal non risulta ancora completato.</p>
            <a class="btn btn--primary" [href]="action()?.['redirectUrl']">Paga con PayPal</a>
          } @else {
            <p>Il pagamento non risulta ancora completato.</p>
          }
          @if (o.paymentDueAt) {
            <p class="muted">
              Gli articoli restano da parte fino alle {{ time(o.paymentDueAt) }}: dopo l'ordine si
              annulla.
            </p>
          }
        </div>
      } @else if (o.status === 'PENDING_PAYMENT' && infoKeys(o).length) {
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
      } @else if (o.status === 'PAID') {
        <p>Grazie! Abbiamo ricevuto il pagamento e prepariamo il tuo ordine.</p>
      } @else if (o.status === 'PROCESSING') {
        <p>
          Stiamo preparando il tuo ordine.
          @if (!o.paidAt) {
            Pagherai con {{ o.paymentMethodName }}.
          }
        </p>
      } @else if (o.status === 'READY_FOR_PICKUP') {
        <p>Puoi passare a ritirarlo da {{ o.pickupPointName }}.</p>
      }
      @if (o.parcels.length) {
        <div class="card stack">
          <h2>Dov'è il pacco</h2>
          @for (p of o.parcels; track $index) {
            <p>
              Spedito il {{ date(p.shippedAt) }}{{ p.carrier ? ' con ' + p.carrier : '' }}.
              @if (p.trackingNumber) {
                Numero di spedizione {{ p.trackingNumber }}.
              }
              @if (p.trackingUrl) {
                <a [href]="p.trackingUrl" target="_blank" rel="noopener">Segui il pacco</a>
              }
            </p>
          }
        </div>
      }
      <div class="card stack">
        <h2>Riepilogo</h2>
        @for (line of o.lines; track $index) {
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
        @if (o.discountTotal > 0) {
          <div class="line">
            <span>Sconti{{ o.discountCode ? ' (codice ' + o.discountCode + ')' : '' }}</span>
            <span>−{{ shop.format({ amount: o.discountTotal, currency: o.currency }) }}</span>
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
        @if (o.refundedTotal > 0) {
          <div class="line">
            <span>Rimborsato</span>
            <span>−{{ shop.format({ amount: o.refundedTotal, currency: o.currency }) }}</span>
          </div>
        }
      </div>
      <div class="card stack">
        @if (o.deliveryMethod === 'PICKUP') {
          <h2>Ritiro</h2>
          <p>{{ o.pickupPointName }}<br />{{ o.pickupPointAddress }}</p>
        } @else if (o.shippingAddress; as a) {
          <h2>Spedizione{{ o.shippingRateName ? ' (' + o.shippingRateName + ')' : '' }}</h2>
          <p>
            {{ o.firstName }} {{ o.lastName }}<br />{{ a.line }}<br />{{ a.postalCode }}
            {{ a.city }} {{ a.province }} · {{ a.country }}
          </p>
        }
        @if (o.invoice) {
          <p class="muted">Fattura richiesta a nome di {{ o.invoice.name }}.</p>
        }
      </div>
      @if (o.paidAt) {
        <app-shop-documents [token]="o.token" />
      }
      @if (o.status === 'SHIPPED' || o.status === 'DELIVERED' || o.status === 'REFUNDED') {
        <app-shop-order-reviews [token]="token()" />
        <app-shop-returns [token]="o.token" />
      }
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
  protected readonly busy = signal(false);
  /** Dati per pagare online salvati alla conferma dell'ordine. */
  protected readonly action = signal<PaymentAction | null>(null);
  private readonly stripeHost = viewChild<ElementRef<HTMLElement>>('stripeHost');
  private stripe: { client: Stripe; elements: StripeElements; element: StripeElement } | null =
    null;

  constructor() {
    effect(() => {
      const token = this.token();
      untracked(() => this.load(token));
    });
    effect(() => {
      const host = this.stripeHost();
      const action = this.action();
      if (host && action?.['provider'] === 'stripe') {
        untracked(() => this.mountStripe(host.nativeElement, action));
      }
    });
    inject(DestroyRef).onDestroy(() => this.stripe?.element.destroy());
  }

  protected online(order: OrderResponse): boolean {
    return ONLINE_PAYMENT_METHODS.includes(order.paymentMethod);
  }

  /** Paga con Stripe senza lasciare la pagina; se la banca vuole una verifica, Stripe torna qui. */
  protected pay(): void {
    if (!this.stripe) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.stripe.client
      .confirmPayment({
        elements: this.stripe.elements,
        confirmParams: { return_url: location.href },
        redirect: 'if_required',
      })
      .then((result) => {
        if (result.error) {
          this.busy.set(false);
          this.error.set(result.error.message ?? 'Il pagamento non è riuscito');
          return;
        }
        this.confirm(this.token());
      });
  }

  private load(token: string): void {
    this.action.set(loadPaymentAction(token));
    this.api.publicShopOrder({ token }).subscribe({
      next: (order) => {
        this.show(order);
        if (order.status === 'PENDING_PAYMENT' && this.online(order)) {
          // Ritorno dal provider (o pagina ricaricata): chiediamo com'e' andata.
          this.confirm(token);
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private confirm(token: string): void {
    this.api.publicShopConfirmPayment({ token }).subscribe({
      next: (order) => {
        this.busy.set(false);
        this.show(order);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private show(order: OrderResponse): void {
    if (order.status !== 'PENDING_PAYMENT') {
      forgetPaymentAction(order.token);
      this.action.set(null);
    }
    this.order.set(order);
  }

  private mountStripe(host: HTMLElement, action: PaymentAction): void {
    if (this.stripe) {
      return;
    }
    loadStripe(action['publishableKey'])
      .then((client) => {
        const elements = client.elements({
          clientSecret: action['clientSecret'],
          locale: this.shop.language() ?? 'it',
        });
        const element = elements.create('payment');
        element.mount(host);
        this.stripe = { client, elements, element };
      })
      .catch((e: unknown) => this.error.set(e instanceof Error ? e.message : String(e)));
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

  protected time(iso: string): string {
    return new Intl.DateTimeFormat(this.shop.language() ?? 'it', { timeStyle: 'short' }).format(
      new Date(iso),
    );
  }

  protected date(iso: string): string {
    return new Intl.DateTimeFormat(this.shop.language() ?? 'it', { dateStyle: 'long' }).format(
      new Date(iso),
    );
  }
}
