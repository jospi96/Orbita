import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  OnInit,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  QuoteRequest,
  QuoteResponse,
  QuoteSettingsDto,
  StorefrontResponse,
} from '@core/api/generated/models';
import {
  NegozioOnlineGestioneService,
  NegozioOnlinePreventiviService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate, formatDateTime, formatMoney, isoDay } from '@shared/util/format';
import { quoteBadge, quoteLabel } from '@shared/util/quote-status';
import { Observable } from 'rxjs';
import { lineForm, QuoteLineForm, QuoteLines, lineTotal } from './quote-lines';

interface QuoteForm {
  storefrontId: string;
  language: string;
  currency: string;
  email: string;
  firstName: string;
  lastName: string;
  phone: string;
  validUntil: string;
  paymentMode: QuoteRequest['paymentMode'];
  customerMessage: string;
  internalNote: string;
}

/** Scrive un preventivo, lo manda al cliente e ne mostra lo stato. */
@Component({
  selector: 'app-quote-editor',
  imports: [FormsModule, Alert, QuoteLines],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page-header">
      <h2>
        {{ quote() ? 'Preventivo ' + quote()!.number : 'Nuovo preventivo' }}
        @if (quote(); as q) {
          <span [class]="badge(q)">{{ label(q) }}</span>
        }
      </h2>
      <button class="btn btn--ghost" type="button" (click)="closed.emit()">
        Torna ai preventivi
      </button>
    </div>
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (notice(); as message) {
      <p class="card" role="status">{{ message }}</p>
    }
    @if (quote(); as q) {
      @if (q.extensionAskedAt) {
        <div class="card stack">
          <h3>Il cliente chiede una proroga</h3>
          @if (q.extensionNote) {
            <p>{{ q.extensionNote }}</p>
          }
          <p class="muted">
            Richiesta del {{ dateTime(q.extensionAskedAt) }}. Sposta la data di validità, cambia
            quello che serve e rimanda il preventivo.
          </p>
        </div>
      }
      @if (q.orderNumber) {
        <p class="card">
          Il cliente l'ha acquistato: ordine <strong>{{ q.orderNumber }}</strong>.
        </p>
      } @else if (q.sentAt && q.status !== 'CANCELLED') {
        <div class="card row">
          <span class="grow">
            @if (q.status === 'DRAFT') {
              Le modifiche non sono ancora arrivate al cliente: rimanda il preventivo.
            } @else {
              Mandato il {{ dateTime(q.sentAt) }}.
              @if (q.acceptedAt) {
                Accettato il {{ dateTime(q.acceptedAt) }}: non scade più, resta da pagare.
              }
            }
          </span>
          @if (q.status !== 'DRAFT') {
            <button class="btn btn--small" type="button" (click)="copyLink(q)">
              Copia il link
            </button>
          }
        </div>
      }
    }
    @if (form(); as v) {
      <form #f="ngForm" (ngSubmit)="save(false)">
        <fieldset class="card stack" [disabled]="closedQuote()">
          <legend>Cliente</legend>
          <div class="row fields">
            <label class="field"
              >Nome <input name="firstName" required maxlength="100" [(ngModel)]="v.firstName"
            /></label>
            <label class="field"
              >Cognome <input name="lastName" required maxlength="100" [(ngModel)]="v.lastName"
            /></label>
            <label class="field"
              >Email
              <input name="email" type="email" required maxlength="200" [(ngModel)]="v.email"
            /></label>
            <label class="field"
              >Telefono (facoltativo) <input name="phone" type="tel" [(ngModel)]="v.phone"
            /></label>
          </div>
        </fieldset>

        <div class="card stack">
          <h2>Righe</h2>
          <app-quote-lines [(lines)]="lines" [currency]="v.currency" [disabled]="closedQuote()" />
          <dl class="totals">
            <dt>Articoli</dt>
            <dd>{{ money(subtotal()) }}</dd>
            <dt>Spedizione</dt>
            <dd>{{ money(shipping()) }}</dd>
            <dt><strong>Totale, IVA inclusa</strong></dt>
            <dd>
              <strong>{{ money(subtotal() + shipping()) }}</strong>
            </dd>
          </dl>
        </div>

        <fieldset class="card stack" [disabled]="closedQuote()">
          <legend>Condizioni</legend>
          <div class="row fields">
            <label class="field"
              >Valido fino al
              <input name="validUntil" type="date" required [(ngModel)]="v.validUntil"
            /></label>
            <label class="field"
              >Pagamento
              <select name="paymentMode" [(ngModel)]="v.paymentMode">
                <option value="PAY_NOW">Subito dal link</option>
                <option value="ACCEPT_FIRST">Il cliente accetta e paga in seguito</option>
              </select>
            </label>
            @if (storefronts().length > 1) {
              <label class="field"
                >Insegna
                <select
                  name="storefrontId"
                  [(ngModel)]="v.storefrontId"
                  (ngModelChange)="useStorefront($event)"
                >
                  @for (s of storefronts(); track s.id) {
                    <option [value]="s.id">{{ s.name }}</option>
                  }
                </select>
              </label>
            }
            @if (storefront(); as s) {
              @if (s.languages.length > 1) {
                <label class="field"
                  >Lingua
                  <select name="language" [(ngModel)]="v.language">
                    @for (l of s.languages; track l) {
                      <option [value]="l">{{ l }}</option>
                    }
                  </select>
                </label>
              }
              @if (s.currencies.length > 1) {
                <label class="field"
                  >Valuta
                  <select name="currency" [disabled]="lines().length > 0" [(ngModel)]="v.currency">
                    @for (c of s.currencies; track c) {
                      <option [value]="c">{{ c }}</option>
                    }
                  </select>
                </label>
              }
            }
          </div>
          <label class="field"
            >Messaggio per il cliente (facoltativo)
            <textarea
              name="customerMessage"
              rows="3"
              maxlength="2000"
              [(ngModel)]="v.customerMessage"
            ></textarea>
          </label>
          <label class="field"
            >Nota interna (facoltativa)
            <textarea
              name="internalNote"
              rows="2"
              maxlength="2000"
              [(ngModel)]="v.internalNote"
            ></textarea>
          </label>
        </fieldset>

        @if (!closedQuote()) {
          <div class="row">
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy() || !f.valid || !lines().length"
              (click)="save(true)"
            >
              {{ quote()?.sentAt ? 'Salva e rimanda' : 'Salva e manda al cliente' }}
            </button>
            <button class="btn" type="submit" [disabled]="busy() || !f.valid || !lines().length">
              Salva la bozza
            </button>
            @if (quote(); as q) {
              <button
                class="btn btn--ghost btn--danger"
                type="button"
                [disabled]="busy()"
                (click)="cancel(q)"
              >
                Annulla il preventivo
              </button>
            }
          </div>
        }
      </form>
    }
  `,
  styles: `
    :host {
      display: block;
    }
    .card {
      margin-bottom: 1rem;
    }
    .fields > .field {
      flex: 1 1 12rem;
    }
    .grow {
      flex: 1;
    }
    .totals {
      display: grid;
      grid-template-columns: max-content max-content;
      gap: 0.3rem 2rem;
      justify-content: end;
      margin: 0;
      font-variant-numeric: tabular-nums;
    }
    .totals dd {
      margin: 0;
      text-align: right;
    }
  `,
})
export class QuoteEditor implements OnInit {
  private readonly api = inject(NegozioOnlinePreventiviService);
  private readonly shopAdmin = inject(NegozioOnlineGestioneService);

  /** Preventivo da aprire; nullo per scriverne uno nuovo. */
  readonly quoteId = input.required<string | null>();
  readonly defaults = input<QuoteSettingsDto | null>(null);
  readonly closed = output();

  protected readonly quote = signal<QuoteResponse | null>(null);
  protected readonly form = signal<QuoteForm | null>(null);
  protected readonly lines = signal<QuoteLineForm[]>([]);
  protected readonly storefronts = signal<StorefrontResponse[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly badge = quoteBadge;
  protected readonly label = quoteLabel;
  protected readonly dateTime = formatDateTime;

  protected readonly closedQuote = computed(() => {
    const status = this.quote()?.status;
    return status === 'ORDERED' || status === 'CANCELLED';
  });
  protected readonly subtotal = computed(() =>
    this.lines().reduce((sum, line) => sum + lineTotal(line), 0),
  );
  protected readonly shipping = computed(() =>
    this.lines().reduce((sum, line) => sum + (line.physical ? line.shipping || 0 : 0), 0),
  );

  ngOnInit(): void {
    this.shopAdmin.shopAdminList().subscribe({
      next: (list) => {
        this.storefronts.set(list);
        this.start(list);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected storefront(): StorefrontResponse | undefined {
    return this.storefronts().find((s) => s.id === this.form()?.storefrontId);
  }

  protected money(amount: number): string {
    return formatMoney(amount, this.form()?.currency ?? 'EUR');
  }

  protected useStorefront(id: string): void {
    const storefront = this.storefronts().find((s) => s.id === id);
    const form = this.form();
    if (storefront && form) {
      this.form.set({
        ...form,
        storefrontId: id,
        language: storefront.defaultLanguage,
        currency: this.lines().length ? form.currency : storefront.defaultCurrency,
      });
    }
  }

  protected save(send: boolean): void {
    const form = this.form();
    if (!form) {
      return;
    }
    const body: QuoteRequest = {
      ...form,
      phone: form.phone || undefined,
      customerMessage: form.customerMessage || undefined,
      internalNote: form.internalNote || undefined,
      lines: this.lines().map((line) => ({
        ...line,
        variantId: line.variantId ?? undefined,
        code: line.code || undefined,
        label: line.label || undefined,
        shipping: line.physical ? line.shipping : 0,
        unitCost: line.unitCost ?? undefined,
      })),
    };
    const id = this.quote()?.id;
    const saved = id
      ? this.api.quoteAdminUpdate({ id, body })
      : this.api.quoteAdminCreate({ body });
    this.run(saved, (quote) => {
      this.show(quote);
      this.notice.set('Bozza salvata.');
      if (send) {
        this.send(quote);
      }
    });
  }

  protected cancel(quote: QuoteResponse): void {
    if (confirm(`Annullare il preventivo ${quote.number}? Il link del cliente non varrà più.`)) {
      this.run(this.api.quoteAdminCancel({ id: quote.id }), (saved) => this.show(saved));
    }
  }

  protected copyLink(quote: QuoteResponse): void {
    void navigator.clipboard
      .writeText(this.link(quote))
      .then(() => this.notice.set('Link copiato.'))
      .catch(() => this.notice.set(`Link del preventivo: ${this.link(quote)}`));
  }

  private send(quote: QuoteResponse): void {
    this.run(this.api.quoteAdminSend({ id: quote.id }), (sent) => {
      this.show(sent);
      this.notice.set(
        sent.url
          ? `Preventivo mandato a ${sent.email}, valido fino al ${formatDate(sent.validUntil)}.`
          : 'Preventivo pronto, ma l’insegna non ha un dominio e l’email non parte: copia il link e mandalo tu.',
      );
    });
  }

  /** Senza un dominio collegato vale l'indirizzo da cui si sta lavorando. */
  private link(quote: QuoteResponse): string {
    return quote.url ?? `${location.origin}/shop/quote/${quote.token}`;
  }

  private start(storefronts: StorefrontResponse[]): void {
    const id = this.quoteId();
    if (id) {
      this.run(this.api.quoteAdminGet({ id }), (quote) => this.show(quote));
      return;
    }
    const first = storefronts.find((s) => s.active) ?? storefronts[0];
    if (!first) {
      this.error.set('Crea prima un’insegna del negozio.');
      return;
    }
    const validUntil = new Date();
    validUntil.setDate(validUntil.getDate() + (this.defaults()?.validDays ?? 30));
    this.form.set({
      storefrontId: first.id,
      language: first.defaultLanguage,
      currency: first.defaultCurrency,
      email: '',
      firstName: '',
      lastName: '',
      phone: '',
      validUntil: isoDay(validUntil),
      paymentMode: this.defaults()?.paymentMode ?? 'PAY_NOW',
      customerMessage: '',
      internalNote: '',
    });
  }

  private show(quote: QuoteResponse): void {
    this.quote.set(quote);
    this.lines.set(quote.lines.map(lineForm));
    this.form.set({
      storefrontId: quote.storefrontId,
      language: quote.language,
      currency: quote.currency,
      email: quote.email,
      firstName: quote.firstName,
      lastName: quote.lastName,
      phone: quote.phone ?? '',
      validUntil: quote.validUntil,
      paymentMode: quote.paymentMode,
      customerMessage: quote.customerMessage ?? '',
      internalNote: quote.internalNote ?? '',
    });
  }

  private run(call: Observable<QuoteResponse>, done: (quote: QuoteResponse) => void): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    call.subscribe({
      next: (quote) => {
        this.busy.set(false);
        done(quote);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
