import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import {
  CheckoutQuote,
  CheckoutResponse,
  PaymentOption,
  PlaceOrderRequest,
} from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Observable, of, switchMap } from 'rxjs';
import { savePaymentAction } from './online-payment';
import { ShopAccountState } from './shop-account.state';
import { ShopState } from './shop.state';

type Delivery = PlaceOrderRequest['deliveryMethod'];

interface Address {
  line: string;
  postalCode: string;
  city: string;
  province: string;
  country: string;
}

const emptyAddress = (): Address => ({
  line: '',
  postalCode: '',
  city: '',
  province: '',
  country: 'IT',
});

/**
 * Checkout, come ospite o con l'account. All'apertura la merce resta prenotata per i minuti impostati dall'azienda
 * (il timer in alto); scaduto il tempo si puo' riprovare. Spedizione e totale si ricalcolano a ogni scelta.
 */
@Component({
  selector: 'app-shop-checkout',
  imports: [FormsModule, RouterLink, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h1>Pagamento</h1>
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (checkout(); as c) {
      <div class="timer" [class.timer--late]="secondsLeft() < 120" role="timer">
        @if (secondsLeft() > 0) {
          Abbiamo tenuto da parte i tuoi articoli per <strong>{{ timeLeft() }}</strong>.
        } @else {
          Il tempo è scaduto e gli articoli sono tornati disponibili.
          <button type="button" class="btn btn--small" (click)="start()">Riprova</button>
        }
      </div>
      <form class="layout" (ngSubmit)="place()" #f="ngForm">
        <div class="steps">
          <fieldset class="card stack">
            <legend>I tuoi dati</legend>
            @if (account.account(); as a) {
              <p class="muted">Sei entrato come {{ a.email }}.</p>
            } @else if (shop.storefront()?.accountsEnabled) {
              <p class="muted">
                Hai già un account? <a [routerLink]="[shop.base, 'account']">Accedi</a>, altrimenti
                compra come ospite.
              </p>
            }
            <label class="field"
              >Email <input name="email" type="email" required [(ngModel)]="email"
            /></label>
            <div class="row">
              <label class="field"
                >Nome <input name="firstName" required [(ngModel)]="firstName"
              /></label>
              <label class="field"
                >Cognome <input name="lastName" required [(ngModel)]="lastName"
              /></label>
            </div>
            <label class="field"
              >Telefono (facoltativo) <input name="phone" type="tel" [(ngModel)]="phone"
            /></label>
            @if (!account.loggedIn() && shop.storefront()?.accountsEnabled) {
              <label class="choice">
                <input type="checkbox" name="wantsAccount" [(ngModel)]="wantsAccount" />
                Crea un account per ritrovare i tuoi ordini
              </label>
              @if (wantsAccount) {
                <label class="field"
                  >Password (almeno 10 caratteri)
                  <input
                    name="password"
                    type="password"
                    autocomplete="new-password"
                    required
                    minlength="10"
                    maxlength="72"
                    [(ngModel)]="password"
                /></label>
              }
            }
          </fieldset>

          @if (c.needsDelivery) {
            <fieldset class="card stack">
              <legend>Consegna</legend>
              <label class="choice">
                <input
                  type="radio"
                  name="delivery"
                  value="SHIPPING"
                  [ngModel]="delivery()"
                  (ngModelChange)="setDelivery($event)"
                />
                Spedizione all'indirizzo
              </label>
              @if (c.pickupPoints.length) {
                <label class="choice">
                  <input
                    type="radio"
                    name="delivery"
                    value="PICKUP"
                    [ngModel]="delivery()"
                    (ngModelChange)="setDelivery($event)"
                  />
                  Ritiro in sede
                </label>
              }
              @if (delivery() === 'SHIPPING') {
                <label class="field"
                  >Indirizzo <input name="line" required [(ngModel)]="address.line"
                /></label>
                <div class="row">
                  <label class="field"
                    >CAP <input name="postalCode" required [(ngModel)]="address.postalCode"
                  /></label>
                  <label class="field"
                    >Città <input name="city" required [(ngModel)]="address.city"
                  /></label>
                  <label class="field"
                    >Provincia <input name="province" [(ngModel)]="address.province"
                  /></label>
                </div>
                @if (c.anyCountry) {
                  <label class="field"
                    >Paese (codice a due lettere, es. IT)
                    <input
                      name="country"
                      required
                      maxlength="2"
                      [ngModel]="country()"
                      (ngModelChange)="setCountry($event)"
                  /></label>
                } @else {
                  <label class="field"
                    >Paese
                    <select
                      name="country"
                      [ngModel]="country()"
                      (ngModelChange)="setCountry($event)"
                    >
                      @for (code of c.countries; track code) {
                        <option [value]="code">{{ countryName(code) }}</option>
                      }
                    </select>
                  </label>
                }
                @if (quote(); as q) {
                  @if (q.shippingOptions.length) {
                    @for (o of q.shippingOptions; track o.rateId) {
                      <label class="choice">
                        <input
                          type="radio"
                          name="rate"
                          [value]="o.rateId"
                          [ngModel]="q.shippingRateId"
                          (ngModelChange)="setRate($event)"
                        />
                        {{ o.name }} · {{ shop.format(o.price) }}
                      </label>
                    }
                  } @else {
                    <p class="warn">Non spediamo in questo paese.</p>
                  }
                  @if (q.shipments > 1) {
                    <p class="note">
                      Gli articoli partono da {{ q.shipments }} magazzini diversi e arrivano in
                      {{ q.shipments }} pacchi.
                      @if (q.extraShipmentsCharge.amount > 0) {
                        Le spedizioni in più costano {{ shop.format(q.extraShipmentsCharge) }}.
                      }
                    </p>
                  }
                }
              } @else {
                @for (p of c.pickupPoints; track p.id) {
                  <label class="choice">
                    <input
                      type="radio"
                      name="pickup"
                      [value]="p.id"
                      [ngModel]="pickupPointId()"
                      (ngModelChange)="setPickup($event)"
                    />
                    <span>
                      <strong>{{ p.name }}</strong> ·
                      {{ p.fee.amount > 0 ? shop.format(p.fee) : 'gratis' }}<br />
                      <span class="muted">{{ p.address }}</span>
                      @if (p.openingHours) {
                        <br /><span class="muted">{{ p.openingHours }}</span>
                      }
                    </span>
                  </label>
                }
              }
            </fieldset>
          }

          <fieldset class="card stack">
            <legend>Pagamento</legend>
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
                  <strong>{{ m.name }}</strong>
                  @if (m.fee.amount > 0) {
                    · supplemento {{ shop.format(m.fee) }}
                  }
                  <br /><span class="muted">{{ m.description }}</span>
                </span>
              </label>
            } @empty {
              <p class="warn">Il negozio non ha ancora attivato metodi di pagamento.</p>
            }
          </fieldset>

          <fieldset class="card stack">
            <legend>Fattura</legend>
            <label class="choice">
              <input
                type="checkbox"
                name="wantsInvoice"
                [ngModel]="wantsInvoice"
                (ngModelChange)="setInvoice($event)"
              />
              Voglio la fattura
            </label>
            @if (wantsInvoice) {
              <label class="field"
                >Ragione sociale o nome e cognome
                <input name="billName" required [(ngModel)]="invoice.name"
              /></label>
              <div class="row">
                <label class="field"
                  >Codice fiscale <input name="taxCode" [(ngModel)]="invoice.taxCode"
                /></label>
                <label class="field"
                  >Partita IVA
                  <input name="vatId" [(ngModel)]="invoice.vatId" (change)="refreshQuote()"
                /></label>
              </div>
              <div class="row">
                <label class="field"
                  >Codice destinatario SDI
                  <input name="sdiCode" maxlength="7" [(ngModel)]="invoice.sdiCode"
                /></label>
                <label class="field"
                  >PEC <input name="pec" type="email" [(ngModel)]="invoice.pec"
                /></label>
              </div>
              <p class="muted">Serve il codice fiscale o la partita IVA.</p>
              @if (!c.needsDelivery || delivery() !== 'SHIPPING') {
                <label class="field"
                  >Indirizzo di fatturazione
                  <input name="billLine" required [(ngModel)]="billing.line"
                /></label>
                <div class="row">
                  <label class="field"
                    >CAP <input name="billPostalCode" required [(ngModel)]="billing.postalCode"
                  /></label>
                  <label class="field"
                    >Città <input name="billCity" required [(ngModel)]="billing.city"
                  /></label>
                  <label class="field"
                    >Provincia <input name="billProvince" [(ngModel)]="billing.province"
                  /></label>
                  <label class="field"
                    >Paese (due lettere)
                    <input
                      name="billCountry"
                      required
                      minlength="2"
                      maxlength="2"
                      [(ngModel)]="billing.country"
                      (change)="refreshQuote()"
                  /></label>
                </div>
              }
            }
          </fieldset>

          <label class="field"
            >Note per il negozio (facoltative)
            <textarea name="note" rows="2" [(ngModel)]="note"></textarea>
          </label>
        </div>

        <aside class="card summary">
          <h2>Riepilogo</h2>
          @for (line of c.cart.lines; track line.variantId) {
            <div class="line">
              <span>{{ line.quantity }} × {{ line.title }}</span>
              <span>{{ shop.format(line.lineTotal) }}</span>
            </div>
          }
          <div class="code">
            <label class="field"
              >Codice sconto
              <input name="discountCode" [(ngModel)]="discountInput" autocomplete="off"
            /></label>
            <button type="button" class="btn btn--small" (click)="applyCode()">Applica</button>
          </div>
          @if (quote(); as q) {
            @if (q.discountError) {
              <p class="warn">{{ q.discountError }}</p>
            }
            <div class="line">
              <span>Prodotti</span><span>{{ shop.format(q.subtotal) }}</span>
            </div>
            @for (d of q.discounts; track d.label) {
              <div class="line discount">
                <span>{{ d.label }}</span>
                <span>{{
                  d.amount.amount > 0 ? '−' + shop.format(d.amount) : 'spedizione gratis'
                }}</span>
              </div>
            }
            @if (c.needsDelivery) {
              <div class="line">
                <span>{{ delivery() === 'PICKUP' ? 'Ritiro' : 'Spedizione' }}</span>
                <span>{{ q.shipping.amount > 0 ? shop.format(q.shipping) : 'gratis' }}</span>
              </div>
            }
            @if (q.paymentFee.amount > 0) {
              <div class="line">
                <span>Supplemento pagamento</span><span>{{ shop.format(q.paymentFee) }}</span>
              </div>
            }
            <div class="line total">
              <span>Totale</span><span>{{ shop.format(q.total) }}</span>
            </div>
            <p class="muted">di cui IVA {{ shop.format(q.vatTotal) }}</p>
          }
          <label class="choice">
            <input type="checkbox" name="terms" required [(ngModel)]="termsAccepted" />
            Accetto le condizioni di vendita
          </label>
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="busy() || secondsLeft() <= 0 || !f.valid || !paymentMethod()"
          >
            Conferma l'ordine
          </button>
        </aside>
      </form>
    } @else if (!error()) {
      <p>Preparo il pagamento…</p>
    }
    <p><a [routerLink]="[shop.base, 'cart']">Torna al carrello</a></p>
  `,
  styles: `
    .timer {
      padding: 0.7rem 1rem;
      border-radius: var(--radius);
      margin-bottom: 1rem;
      background: color-mix(in srgb, var(--color-primary) 12%, var(--color-surface));
    }
    .timer--late {
      background: color-mix(in srgb, #b00020 15%, var(--color-surface));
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
    fieldset {
      border: none;
    }
    legend {
      font-weight: 700;
      font-size: 1.1rem;
    }
    .row {
      display: flex;
      gap: 0.8rem;
      flex-wrap: wrap;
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
    .code {
      display: flex;
      gap: 0.5rem;
      align-items: flex-end;
    }
    .code .field {
      flex: 1;
    }
    .discount {
      color: var(--color-primary);
    }
    .total {
      font-size: 1.3rem;
      font-weight: 700;
    }
    .muted {
      opacity: 0.7;
    }
    .warn {
      color: #b00020;
    }
    .note {
      font-size: 0.9rem;
    }
  `,
})
export class ShopCheckoutPage implements OnInit {
  protected readonly shop = inject(ShopState);
  protected readonly account = inject(ShopAccountState);
  private readonly api = inject(NegozioOnlineService);
  private readonly router = inject(Router);

  protected readonly checkout = signal<CheckoutResponse | null>(null);
  protected readonly quote = signal<CheckoutQuote | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly delivery = signal<Delivery>('SHIPPING');
  protected readonly country = signal('IT');
  protected readonly rateId = signal<string | null>(null);
  protected readonly pickupPointId = signal<string | null>(null);
  protected readonly paymentMethod = signal<string | null>(null);
  /** Codice sconto applicato al riepilogo (quello scritto diventa attivo con "Applica"). */
  protected readonly discountCode = signal<string | null>(null);
  private readonly now = signal(Date.now());

  protected email = '';
  protected wantsAccount = false;
  protected password = '';
  protected firstName = '';
  protected lastName = '';
  protected phone = '';
  protected note = '';
  protected address: Address = emptyAddress();
  protected wantsInvoice = false;
  protected invoice = { name: '', taxCode: '', vatId: '', sdiCode: '', pec: '' };
  /** Indirizzo di fatturazione, chiesto solo quando non c'è quello di spedizione. */
  protected billing: Address = emptyAddress();
  protected termsAccepted = false;
  protected discountInput = '';

  protected readonly secondsLeft = computed(() => {
    const c = this.checkout();
    return c ? Math.max(0, Math.floor((Date.parse(c.expiresAt) - this.now()) / 1000)) : 0;
  });

  protected readonly timeLeft = computed(() => {
    const s = this.secondsLeft();
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  });

  /** Metodi di pagamento validi per la consegna scelta (es. niente contrassegno senza consegna). */
  protected readonly payments = computed<PaymentOption[]>(() => {
    const c = this.checkout();
    const delivery = c?.needsDelivery ? this.delivery() : 'NONE';
    return (c?.paymentMethods ?? []).filter((m) => m.deliveryMethods.includes(delivery));
  });

  constructor() {
    const timer = setInterval(() => this.now.set(Date.now()), 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
    effect(() => {
      const account = this.account.account();
      if (account && !this.email) {
        this.email = account.email;
        this.firstName = account.firstName;
        this.lastName = account.lastName;
        this.phone = account.phone ?? '';
      }
    });
  }

  ngOnInit(): void {
    this.start();
  }

  protected start(): void {
    const token = this.shop.cart()?.token ?? localStorage.getItem('orbita.shop.cart');
    if (!token) {
      void this.router.navigate([this.shop.base, 'cart']);
      return;
    }
    this.error.set(null);
    this.api.publicShopStartCheckout({ token }).subscribe({
      next: (checkout) => {
        this.now.set(Date.now());
        this.checkout.set(checkout);
        if (!checkout.countries.includes(this.country()) && checkout.countries.length) {
          this.country.set(checkout.countries[0]);
          this.address.country = checkout.countries[0];
        }
        if (!this.payments().some((m) => m.code === this.paymentMethod())) {
          this.paymentMethod.set(this.payments()[0]?.code ?? null);
        }
        this.refreshQuote();
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected setDelivery(value: Delivery): void {
    this.delivery.set(value);
    if (value === 'PICKUP' && !this.pickupPointId()) {
      this.pickupPointId.set(this.checkout()?.pickupPoints[0]?.id ?? null);
    }
    if (!this.payments().some((m) => m.code === this.paymentMethod())) {
      this.paymentMethod.set(this.payments()[0]?.code ?? null);
    }
    this.refreshQuote();
  }

  protected setCountry(value: string): void {
    const code = (value ?? '').toUpperCase();
    this.country.set(code);
    this.address.country = code;
    if (code.length === 2) {
      this.refreshQuote();
    }
  }

  protected setRate(id: string): void {
    this.rateId.set(id);
    this.refreshQuote();
  }

  protected setPickup(id: string): void {
    this.pickupPointId.set(id);
    this.refreshQuote();
  }

  protected setPayment(code: string): void {
    this.paymentMethod.set(code);
    this.refreshQuote();
  }

  protected setInvoice(value: boolean): void {
    this.wantsInvoice = value;
    this.refreshQuote();
  }

  /** Paese che decide l'IVA: quello di spedizione o, per i prodotti virtuali, di fatturazione. */
  private vatCountry(delivery: Delivery): string | undefined {
    if (delivery === 'SHIPPING') {
      return this.country();
    }
    const billing = this.billing.country.toUpperCase();
    return delivery === 'NONE' && this.wantsInvoice && /^[A-Z]{2}$/.test(billing)
      ? billing
      : undefined;
  }

  protected applyCode(): void {
    this.discountCode.set(this.discountInput.trim() || null);
    this.refreshQuote();
  }

  protected countryName(code: string): string {
    try {
      return (
        new Intl.DisplayNames([this.shop.language() ?? 'it'], { type: 'region' }).of(code) ?? code
      );
    } catch {
      return code;
    }
  }

  protected place(): void {
    const c = this.checkout();
    const quote = this.quote();
    const token = c?.cart.token;
    const payment = this.paymentMethod();
    if (!c || !token || !payment) {
      return;
    }
    const delivery: Delivery = c.needsDelivery ? this.delivery() : 'NONE';
    const body: PlaceOrderRequest = {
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
      shippingRateId: delivery === 'SHIPPING' ? (quote?.shippingRateId ?? undefined) : undefined,
      pickupPointId: delivery === 'PICKUP' ? (this.pickupPointId() ?? undefined) : undefined,
      paymentMethod: payment,
      invoice: this.wantsInvoice
        ? {
            name: this.invoice.name,
            taxCode: this.invoice.taxCode || undefined,
            vatId: this.invoice.vatId || undefined,
            sdiCode: this.invoice.sdiCode || undefined,
            pec: this.invoice.pec || undefined,
            address:
              delivery === 'SHIPPING'
                ? undefined
                : {
                    ...this.billing,
                    province: this.billing.province || null,
                    country: this.billing.country.toUpperCase(),
                  },
          }
        : undefined,
      termsAccepted: this.termsAccepted,
      discountCode: quote?.discountCode ?? undefined,
      returnUrl: `${location.origin}${this.shop.base}/order/{token}`,
    };
    this.busy.set(true);
    this.error.set(null);
    // Con "crea un account" l'ordine nasce gia' collegato; il carrello resta lo stesso.
    const ready: Observable<unknown> =
      this.wantsAccount && !this.account.loggedIn()
        ? this.account.register({
            email: this.email,
            firstName: this.firstName,
            lastName: this.lastName,
            phone: this.phone || undefined,
            password: this.password,
          })
        : of(null);
    const place = () => this.api.publicShopPlaceOrder({ token, body, ...this.account.header() });
    ready.pipe(switchMap(place)).subscribe({
      next: (order) => {
        this.busy.set(false);
        this.shop.reloadCart();
        const action = order.paymentAction ?? {};
        if (action['provider'] === 'paypal' && action['redirectUrl']) {
          // Il cliente approva su PayPal e torna sulla pagina dell'ordine.
          savePaymentAction(order.token, action);
          location.assign(action['redirectUrl']);
          return;
        }
        savePaymentAction(order.token, action);
        void this.router.navigate([this.shop.base, 'order', order.token]);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  protected refreshQuote(): void {
    const c = this.checkout();
    if (!c) {
      return;
    }
    const delivery: Delivery = c.needsDelivery ? this.delivery() : 'NONE';
    this.api
      .publicShopQuote({
        token: c.cart.token,
        body: {
          deliveryMethod: delivery,
          country: this.vatCountry(delivery),
          shippingRateId: this.rateId() ?? undefined,
          pickupPointId: delivery === 'PICKUP' ? (this.pickupPointId() ?? undefined) : undefined,
          paymentMethod: this.paymentMethod() ?? undefined,
          discountCode: this.discountCode() ?? undefined,
          vatId: (this.wantsInvoice && this.invoice.vatId) || undefined,
        },
      })
      .subscribe({
        next: (quote) => this.quote.set(quote),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }
}
