import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import {
  CheckoutQuote,
  PaymentOption,
  PublicQuoteResponse,
  QuoteOrderRequest,
} from '@core/api/generated/models';
import { VetrinaPubblicaPreventiviService } from '@core/api/generated/services';
import { Alert } from '@shared/ui/alert/alert';
import { Observable } from 'rxjs';
import { Address, Delivery, emptyAddress, emptyInvoice, invoiceBody, vatCountry } from './buyer';
import { savePaymentAction } from './online-payment';
import { ShopAccountState } from './shop-account.state';
import { ShopAddressFields } from './shop-address-fields';
import { ShopInvoiceFields } from './shop-invoice-fields';
import { ShopState } from './shop.state';

/** Preventivo aperto dal link del cliente: lo legge, chiede una proroga, lo accetta e lo compra. */
@Component({
  selector: 'app-shop-quote',
  imports: [FormsModule, RouterLink, Alert, ShopAddressFields, ShopInvoiceFields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (quote(); as q) {
      <h1>{{ shop.t('Preventivo {0}', q.number) }}</h1>
      @if (q.status === 'ORDERED') {
        <p>
          {{ shop.t('Hai già acquistato questo preventivo.') }}
          @if (q.orderToken) {
            <a [routerLink]="[shop.base, 'order', q.orderToken]">{{
              shop.t('Vai al tuo ordine')
            }}</a>
          }
        </p>
      } @else if (q.expired) {
        <p>{{ shop.t('Questo preventivo è scaduto il {0}.', day(q.validUntil)) }}</p>
      } @else if (q.status === 'ACCEPTED') {
        <p>
          {{ shop.t('Hai accettato il preventivo: puoi pagarlo quando vuoi da questa pagina.') }}
        </p>
      } @else {
        <p>{{ shop.t('Valido fino al {0}.', day(q.validUntil)) }}</p>
      }
      @if (q.message) {
        <p class="message">{{ q.message }}</p>
      }

      <div class="card stack block">
        <h2>{{ shop.t('Articoli') }}</h2>
        @for (line of q.lines; track $index) {
          <div class="line">
            <span>
              {{ line.quantity }} × {{ line.title }} {{ line.label ? '(' + line.label + ')' : '' }}
              <br />
              <span class="muted">
                @if (line.discountPercent > 0) {
                  <s>{{ money(line.listPrice) }}</s>
                }
                {{ shop.t("{0} l'uno", money(line.unitPrice)) }}
                @if (line.shipping > 0) {
                  {{ shop.t('· spedizione {0}', money(line.shipping)) }}
                }
              </span>
            </span>
            <span>{{ money(line.lineTotal) }}</span>
          </div>
        }
        <div class="line">
          <span>{{ shop.t('Articoli') }}</span><span>{{ money(q.subtotal) }}</span>
        </div>
        @if (q.shipping > 0) {
          <div class="line">
            <span>{{ shop.t('Spedizione') }}</span><span>{{ money(q.shipping) }}</span>
          </div>
        }
        <div class="line total">
          <span>{{ shop.t('Totale') }}</span><span>{{ money(q.total) }}</span>
        </div>
      </div>

      @if (q.status === 'SENT') {
        @if (q.extensionAsked) {
          <p role="status">
            {{
              shop.t(
                'Abbiamo ricevuto la tua richiesta di proroga: ti rimanderemo il preventivo aggiornato.'
              )
            }}
          </p>
        } @else {
          <details class="card block" [open]="q.expired">
            <summary>{{ shop.t('Ti serve più tempo?') }}</summary>
            <form class="stack" (ngSubmit)="askExtension()">
              <label class="field"
                >{{ shop.t('Messaggio per il negozio (facoltativo)') }}
                <textarea
                  name="extensionNote"
                  rows="2"
                  maxlength="1000"
                  [(ngModel)]="extensionNote"
                ></textarea>
              </label>
              <div>
                <button class="btn" type="submit" [disabled]="busy()">
                  {{ shop.t('Chiedi una proroga') }}
                </button>
              </div>
            </form>
          </details>
        }
      }

      @if (canAccept()) {
        <div class="card stack block">
          <h2>{{ shop.t('Accetta il preventivo') }}</h2>
          <p>
            {{
              shop.t(
                'Una volta accettato non scade più: potrai pagarlo in seguito da questa pagina.'
              )
            }}
          </p>
          <div>
            <button class="btn btn--primary" type="button" [disabled]="busy()" (click)="accept()">
              {{ shop.t('Accetta il preventivo') }}
            </button>
          </div>
        </div>
      }

      @if (canBuy()) {
        <form class="layout" (ngSubmit)="place()" #f="ngForm">
          <div class="steps">
            <fieldset class="card stack">
              <legend>{{ shop.t('I tuoi dati') }}</legend>
              <label class="field"
                >{{ shop.t('Email') }}
                <input name="email" type="email" required [(ngModel)]="email"
              /></label>
              <div class="row">
                <label class="field"
                  >{{ shop.t('Nome') }} <input name="firstName" required [(ngModel)]="firstName"
                /></label>
                <label class="field"
                  >{{ shop.t('Cognome') }} <input name="lastName" required [(ngModel)]="lastName"
                /></label>
              </div>
              <label class="field"
                >{{ shop.t('Telefono (facoltativo)') }}
                <input name="phone" type="tel" [(ngModel)]="phone"
              /></label>
            </fieldset>

            @if (q.needsDelivery) {
              <fieldset class="card stack">
                <legend>{{ shop.t('Consegna') }}</legend>
                <label class="choice">
                  <input
                    type="radio"
                    name="delivery"
                    value="SHIPPING"
                    [ngModel]="delivery()"
                    (ngModelChange)="setDelivery($event)"
                  />
                  {{ shop.t("Spedizione all'indirizzo") }}
                </label>
                @for (p of q.pickupPoints; track p.id) {
                  <label class="choice">
                    <input
                      type="radio"
                      name="delivery"
                      [value]="p.id"
                      [ngModel]="delivery() === 'PICKUP' ? pickupPointId() : delivery()"
                      (ngModelChange)="setPickup($event)"
                    />
                    <span>
                      {{ shop.t('Ritiro da') }} <strong>{{ p.name }}</strong> ·
                      {{ p.fee.amount > 0 ? shop.format(p.fee) : shop.t('gratis') }}<br />
                      <span class="muted">{{ p.address }}</span>
                    </span>
                  </label>
                }
                @if (delivery() === 'SHIPPING') {
                  <app-shop-address-fields
                    [address]="address"
                    [countries]="q.allCountries ? [] : q.countries"
                    (countryChanged)="refresh()"
                  />
                }
              </fieldset>
            }

            <fieldset class="card stack">
              <legend>{{ shop.t('Pagamento') }}</legend>
              @for (m of payments(); track m.code) {
                <label class="choice">
                  <input
                    type="radio"
                    name="payment"
                    [value]="m.code"
                    [ngModel]="paymentMethod()"
                    (ngModelChange)="setPayment($event)"
                  />
                  <span>
                    <strong>{{ shop.paymentName(m.code, m.name) }}</strong>
                    @if (m.fee.amount > 0) {
                      {{ shop.t('· supplemento {0}', shop.format(m.fee)) }}
                    }
                    <br /><span class="muted">{{
                      shop.paymentDescription(m.code, m.description)
                    }}</span>
                  </span>
                </label>
              } @empty {
                <p class="warn">
                  {{ shop.t('Il negozio non ha ancora attivato metodi di pagamento.') }}
                </p>
              }
            </fieldset>

            <fieldset class="card stack">
              <legend>{{ shop.t('Fattura') }}</legend>
              <label class="choice">
                <input
                  type="checkbox"
                  name="wantsInvoice"
                  [ngModel]="wantsInvoice"
                  (ngModelChange)="setInvoice($event)"
                />
                {{ shop.t('Voglio la fattura') }}
              </label>
              @if (wantsInvoice) {
                <app-shop-invoice-fields
                  [invoice]="invoice"
                  [billing]="billing"
                  [askAddress]="method() !== 'SHIPPING'"
                  (vatChanged)="refresh()"
                />
              }
            </fieldset>

            <label class="field"
              >{{ shop.t('Note per il negozio (facoltative)') }}
              <textarea name="note" rows="2" maxlength="1000" [(ngModel)]="note"></textarea>
            </label>
          </div>

          <aside class="card summary">
            <h2>{{ shop.t('Riepilogo') }}</h2>
            @if (totals(); as t) {
              <div class="line">
                <span>{{ shop.t('Articoli') }}</span><span>{{ shop.format(t.subtotal) }}</span>
              </div>
              @if (q.needsDelivery) {
                <div class="line">
                  <span>{{
                    delivery() === 'PICKUP' ? shop.t('Ritiro') : shop.t('Spedizione')
                  }}</span>
                  <span>{{
                    t.shipping.amount > 0 ? shop.format(t.shipping) : shop.t('gratis')
                  }}</span>
                </div>
              }
              @if (t.paymentFee.amount > 0) {
                <div class="line">
                  <span>{{ shop.t('Supplemento pagamento') }}</span><span>{{
                    shop.format(t.paymentFee)
                  }}</span>
                </div>
              }
              <div class="line total">
                <span>{{ shop.t('Totale') }}</span><span>{{ shop.format(t.total) }}</span>
              </div>
              <p class="muted">{{ shop.t('di cui IVA {0}', shop.format(t.vatTotal)) }}</p>
            }
            <label class="choice">
              <input type="checkbox" name="terms" required [(ngModel)]="termsAccepted" />
              {{ shop.t('Accetto le condizioni di vendita') }}
            </label>
            <button
              class="btn btn--primary"
              type="submit"
              [disabled]="busy() || !f.valid || !paymentMethod()"
            >
              {{ shop.t('Acquista') }}
            </button>
          </aside>
        </form>
      }
    }
    <p>
      <a [routerLink]="shop.base">{{ shop.t('Torna al negozio') }}</a>
    </p>
  `,
  styles: `
    .block {
      margin-bottom: 1rem;
    }
    .message {
      white-space: pre-line;
    }
    summary {
      cursor: pointer;
      font-weight: 500;
    }
    details .stack {
      margin-top: 1rem;
    }
    .layout {
      display: grid;
      grid-template-columns: minmax(0, 2fr) minmax(16rem, 1fr);
      gap: 1.5rem;
      align-items: start;
    }
    @media (max-width: 800px) {
      .layout {
        grid-template-columns: 1fr;
      }
    }
    .steps {
      display: grid;
      gap: 1rem;
    }
    .row .field {
      flex: 1 1 10rem;
    }
    .choice {
      display: flex;
      gap: 0.6rem;
      align-items: flex-start;
    }
    .summary {
      position: sticky;
      top: 1rem;
      display: grid;
      gap: 0.5rem;
    }
    .line {
      display: flex;
      justify-content: space-between;
      gap: 1rem;
    }
    .total {
      font-size: 1.2rem;
      font-weight: 600;
    }
    .warn {
      color: var(--color-danger);
    }
  `,
})
export class ShopQuotePage {
  protected readonly shop = inject(ShopState);
  private readonly account = inject(ShopAccountState);
  private readonly api = inject(VetrinaPubblicaPreventiviService);
  private readonly router = inject(Router);

  readonly token = input.required<string>();
  protected readonly quote = signal<PublicQuoteResponse | null>(null);
  protected readonly totals = signal<CheckoutQuote | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly delivery = signal<Delivery>('SHIPPING');
  protected readonly pickupPointId = signal<string | null>(null);
  protected readonly paymentMethod = signal<string | null>(null);

  protected email = '';
  protected firstName = '';
  protected lastName = '';
  protected phone = '';
  protected note = '';
  protected extensionNote = '';
  protected address: Address = emptyAddress();
  protected wantsInvoice = false;
  protected invoice = emptyInvoice();
  protected billing: Address = emptyAddress();
  protected termsAccepted = false;

  protected readonly method = computed<Delivery>(() =>
    this.quote()?.needsDelivery ? this.delivery() : 'NONE',
  );

  protected readonly canAccept = computed(() => {
    const q = this.quote();
    return q?.status === 'SENT' && !q.expired && q.paymentMode === 'ACCEPT_FIRST';
  });

  protected readonly canBuy = computed(() => {
    const q = this.quote();
    return (
      q?.status === 'ACCEPTED' ||
      (q?.status === 'SENT' && !q.expired && q.paymentMode === 'PAY_NOW')
    );
  });

  /** Metodi di pagamento validi per la consegna scelta. */
  protected readonly payments = computed<PaymentOption[]>(() =>
    (this.quote()?.paymentMethods ?? []).filter((m) => m.deliveryMethods.includes(this.method())),
  );

  constructor() {
    effect(() => {
      const token = this.token();
      untracked(() => this.run(this.api.publicQuoteGet({ token }), (quote) => this.open(quote)));
    });
  }

  protected day(isoDate: string): string {
    return new Intl.DateTimeFormat(this.shop.language() ?? 'it', { dateStyle: 'long' }).format(
      new Date(`${isoDate}T00:00:00`),
    );
  }

  protected money(amount: number): string {
    return this.shop.format({ amount, currency: this.quote()!.currency });
  }

  protected askExtension(): void {
    this.run(
      this.api.publicQuoteAskExtension({
        token: this.token(),
        body: { note: this.extensionNote || undefined },
      }),
      (quote) => this.quote.set(quote),
    );
  }

  protected accept(): void {
    const revision = this.quote()!.revision;
    this.run(this.api.publicQuoteAccept({ token: this.token(), body: { revision } }), (quote) =>
      this.open(quote),
    );
  }

  protected setDelivery(value: Delivery): void {
    this.delivery.set(value);
    this.keepPayment();
    this.refresh();
  }

  protected setPickup(id: string): void {
    this.pickupPointId.set(id);
    this.setDelivery('PICKUP');
  }

  protected setPayment(code: string): void {
    this.paymentMethod.set(code);
    this.refresh();
  }

  protected setInvoice(value: boolean): void {
    this.wantsInvoice = value;
    this.refresh();
  }

  protected refresh(): void {
    const delivery = this.method();
    this.api
      .publicQuoteSummary({
        token: this.token(),
        body: {
          deliveryMethod: delivery,
          country: this.country(delivery),
          pickupPointId: this.pickup(delivery),
          paymentMethod: this.paymentMethod() ?? undefined,
          vatId: (this.wantsInvoice && this.invoice.vatId) || undefined,
        },
      })
      .subscribe({
        next: (totals) => this.totals.set(totals),
        error: (e: unknown) => this.error.set(this.shop.problem(e)),
      });
  }

  protected place(): void {
    const quote = this.quote();
    const paymentMethod = this.paymentMethod();
    if (!quote || !paymentMethod) {
      return;
    }
    const delivery = this.method();
    const body: QuoteOrderRequest = {
      revision: quote.revision,
      order: {
        email: this.email,
        firstName: this.firstName,
        lastName: this.lastName,
        phone: this.phone || undefined,
        note: this.note || undefined,
        deliveryMethod: delivery,
        shippingAddress:
          delivery === 'SHIPPING'
            ? { ...this.address, province: this.address.province || null }
            : undefined,
        pickupPointId: this.pickup(delivery),
        paymentMethod,
        invoice: this.wantsInvoice ? invoiceBody(this.invoice, this.billing, delivery) : undefined,
        termsAccepted: this.termsAccepted,
        returnUrl: `${location.origin}${this.shop.base}/order/{token}`,
      },
    };
    this.run(
      this.api.publicQuoteOrder({ token: this.token(), body, ...this.account.header() }),
      (order) => {
        const action = order.paymentAction ?? {};
        savePaymentAction(order.token, action);
        if (action['provider'] === 'paypal' && action['redirectUrl']) {
          location.assign(action['redirectUrl']);
          return;
        }
        void this.router.navigate([this.shop.base, 'order', order.token]);
      },
    );
  }

  private open(quote: PublicQuoteResponse): void {
    this.quote.set(quote);
    this.email = quote.email;
    this.firstName = quote.firstName;
    this.lastName = quote.lastName;
    this.phone = quote.phone ?? '';
    if (!quote.allCountries && !quote.countries.includes(this.address.country)) {
      this.address.country = quote.countries[0] ?? 'IT';
    }
    this.keepPayment();
    if (this.canBuy()) {
      this.refresh();
    }
  }

  private keepPayment(): void {
    if (!this.payments().some((m) => m.code === this.paymentMethod())) {
      this.paymentMethod.set(this.payments()[0]?.code ?? null);
    }
  }

  private country(delivery: Delivery): string | undefined {
    return vatCountry(
      delivery,
      this.address.country,
      this.wantsInvoice ? this.billing.country : null,
    );
  }

  private pickup(delivery: Delivery): string | undefined {
    return delivery === 'PICKUP' ? (this.pickupPointId() ?? undefined) : undefined;
  }

  private run<T>(call: Observable<T>, done: (result: T) => void): void {
    this.busy.set(true);
    this.error.set(null);
    call.subscribe({
      next: (result) => {
        this.busy.set(false);
        done(result);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(this.shop.problem(e));
      },
    });
  }
}
