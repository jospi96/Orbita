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
import {
  MarketplaceOrderCompletion,
  OrderArticle,
  OrderManagementResponse,
  RecipientDto,
} from '@core/api/generated/models';
import { NegozioOnlineEvasioneEResiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import {
  cleanRecipient,
  emptyRecipient,
  RecipientForm,
} from '@shared/components/recipient-form/recipient-form';
import { Alert } from '@shared/ui/alert/alert';
import { formatMoney } from '@shared/util/format';
import { ORDER_GAP_LABELS } from '@shared/util/order-origin';
import { Observable } from 'rxjs';

interface LineForm {
  variantId: string | null;
  /** Prodotto abbinato, o codice usato sul marketplace. */
  code: string;
  title: string;
  quantity: number;
  unitPrice: number | null;
  vatRate: number | null;
}

interface Draft {
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  address: RecipientDto['address'];
  lines: LineForm[];
  shipping: number | null;
  invoice: boolean;
  recipient: RecipientDto;
}

/** Dati che un marketplace non ha comunicato: li scrive l'operatore, poi l'ordine prosegue da solo. */
@Component({
  selector: 'app-order-completion',
  imports: [FormsModule, Alert, RecipientForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let m = management();
    @let o = m.order;
    @if (missing().length) {
      <div class="card stack">
        <h3>{{ waiting() ? 'In attesa di ' + channel() : 'Dati da completare' }}</h3>
        <p>
          @if (waiting()) {
            Il pagamento non è ancora confermato: {{ missing().join(', ') }} possono ancora arrivare
            da {{ channel() }}.
          } @else {
            {{ channel() }} non ha comunicato, o Orbita non ha potuto completare:
            {{ missing().join(', ') }}.
            @if (!m.gaps?.billable) {
              Finché mancano, l'ordine non va in fattura né nei corrispettivi.
            }
          }
        </p>
        @if (lacksStock()) {
          <p>
            In magazzino non c'era abbastanza merce per questo ordine. Carica i pezzi e riprova,
            oppure segnala che hai già sistemato le giacenze.
          </p>
          <div class="actions">
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy()"
              (click)="resolveStock(true)"
            >
              Riprova lo scarico
            </button>
            <button
              class="btn btn--ghost"
              type="button"
              [disabled]="busy()"
              (click)="resolveStock(false)"
            >
              Già sistemato
            </button>
          </div>
        }
      </div>
    }
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (draft(); as d) {
      <form class="card stack" #form="ngForm" (ngSubmit)="form.valid && save(d)">
        <h3>Cliente e consegna</h3>
        <div class="row">
          <label class="field"
            >Nome <input name="firstName" maxlength="100" [(ngModel)]="d.firstName"
          /></label>
          <label class="field"
            >Cognome <input name="lastName" maxlength="100" [(ngModel)]="d.lastName"
          /></label>
          <label class="field"
            >Email <input name="email" type="email" maxlength="200" [(ngModel)]="d.email"
          /></label>
          <label class="field"
            >Telefono <input name="phone" maxlength="50" [(ngModel)]="d.phone"
          /></label>
        </div>
        <label class="field"
          >Indirizzo
          <input
            name="line"
            maxlength="300"
            [required]="hasAddress(d)"
            [(ngModel)]="d.address.line"
        /></label>
        <div class="row">
          <label class="field"
            >CAP
            <input
              name="postalCode"
              maxlength="20"
              [required]="hasAddress(d)"
              [(ngModel)]="d.address.postalCode"
          /></label>
          <label class="field"
            >Città
            <input
              name="city"
              maxlength="100"
              [required]="hasAddress(d)"
              [(ngModel)]="d.address.city"
          /></label>
          <label class="field"
            >Provincia <input name="province" maxlength="50" [(ngModel)]="d.address.province"
          /></label>
          <label class="field"
            >Paese (due lettere)
            <input
              name="country"
              required
              pattern="[A-Za-z]{2}"
              maxlength="2"
              [readonly]="!!o.paidAt"
              [(ngModel)]="d.address.country"
          /></label>
        </div>

        @if (!o.paidAt) {
          <h3>Articoli e importi</h3>
          <p class="muted">
            Prezzi IVA inclusa, in {{ o.currency }}, come li ha pagati il cliente.
          </p>
          @for (l of d.lines; track $index) {
            <div class="row line">
              <label class="field grow"
                >Articolo ({{ l.quantity }} pz)
                <input
                  [name]="'title-' + $index"
                  required
                  maxlength="200"
                  [readonly]="!!l.variantId"
                  [(ngModel)]="l.title"
              /></label>
              <label class="field"
                >Prezzo di un pezzo
                <input
                  [name]="'price-' + $index"
                  type="number"
                  min="0"
                  step="0.01"
                  [required]="pricing(d)"
                  [(ngModel)]="l.unitPrice"
              /></label>
              @if (!l.variantId) {
                <label class="field"
                  >Aliquota IVA %
                  <input
                    [name]="'vat-' + $index"
                    type="number"
                    min="0"
                    max="100"
                    step="0.01"
                    [(ngModel)]="l.vatRate"
                /></label>
              }
            </div>
            <div class="row">
              <span class="muted">
                {{ l.variantId ? 'Prodotto ' + l.code : 'Non in catalogo' }}
                @if (!l.variantId && l.code) {
                  · codice sul canale {{ l.code }}
                }
              </span>
              <button class="btn btn--ghost btn--small" type="button" (click)="startSearch($index)">
                {{ l.variantId ? 'Cambia prodotto' : 'Abbina a un prodotto' }}
              </button>
            </div>
            @if (searching() === $index) {
              <div class="row">
                <label class="field grow"
                  >Cerca nel catalogo
                  <input
                    type="search"
                    placeholder="Codice o nome"
                    [ngModelOptions]="{ standalone: true }"
                    [(ngModel)]="query"
                    (keydown.enter)="$event.preventDefault(); search()"
                /></label>
                <button class="btn" type="button" (click)="search()">Cerca</button>
              </div>
              <ul class="found">
                @for (a of found(); track a.variantId) {
                  <li>
                    <button class="btn btn--ghost btn--small" type="button" (click)="link(l, a)">
                      {{ a.code }} · {{ a.title }}{{ a.label ? ' (' + a.label + ')' : '' }} ·
                      {{ money(a.price, 'EUR') }}
                    </button>
                  </li>
                } @empty {
                  @if (found()) {
                    <li class="muted">Nessun prodotto trovato.</li>
                  }
                }
              </ul>
            }
          }
          <label class="field shipping"
            >Spedizione pagata dal cliente
            <input name="shipping" type="number" min="0" step="0.01" [(ngModel)]="d.shipping"
          /></label>
          <label class="check">
            <input type="checkbox" name="wantsInvoice" [(ngModel)]="d.invoice" />
            Il cliente vuole la fattura (altrimenti va nei corrispettivi)
          </label>
          @if (d.invoice) {
            <app-recipient-form [value]="d.recipient" />
          }
        }
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy() || form.invalid">
            Salva i dati
          </button>
          @if (!needed()) {
            <button class="btn btn--ghost" type="button" (click)="draft.set(null)">Annulla</button>
          }
        </div>
      </form>
    } @else {
      <div>
        <button class="btn btn--ghost btn--small" type="button" (click)="edit()">
          Correggi cliente e indirizzo
        </button>
      </div>
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: 1rem;
      margin-top: 1rem;
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.6rem;
    }
    .grow {
      flex: 2 1 14rem;
    }
    .shipping {
      max-width: 16rem;
    }
    .found {
      list-style: none;
      margin: 0;
      padding: 0;
    }
  `,
})
export class OrderCompletion {
  private readonly api = inject(NegozioOnlineEvasioneEResiService);

  readonly management = input.required<OrderManagementResponse>();
  readonly completed = output<OrderManagementResponse>();

  protected readonly draft = signal<Draft | null>(null);
  protected readonly searching = signal<number | null>(null);
  protected readonly found = signal<OrderArticle[] | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly money = formatMoney;
  protected query = '';

  private readonly gaps = computed(() => this.management().gaps?.missing ?? []);
  protected readonly missing = computed(() => this.gaps().map((gap) => ORDER_GAP_LABELS[gap]));
  protected readonly lacksStock = computed(() => this.gaps().includes('STOCK'));
  protected readonly waiting = computed(() => !this.management().gaps?.paid);
  /** Vero se manca qualcosa che si scrive in questo modulo. */
  protected readonly needed = computed(
    () => !this.waiting() && this.gaps().some((gap) => gap !== 'STOCK'),
  );
  protected readonly channel = computed(
    () => this.management().order.marketplace?.name ?? 'Il marketplace',
  );

  constructor() {
    effect(() => {
      const needed = this.needed();
      this.management();
      untracked(() => {
        this.searching.set(null);
        if (needed) {
          this.edit();
        } else {
          this.draft.set(null);
        }
      });
    });
  }

  protected edit(): void {
    const { order } = this.management();
    const unpriced = this.gaps().includes('PRICES');
    const unknown = this.gaps().includes('PRODUCT');
    const name = `${order.firstName} ${order.lastName}`.trim();
    const address = order.shippingAddress ?? emptyRecipient().address;
    this.draft.set({
      firstName: order.firstName,
      lastName: order.lastName,
      email: order.email,
      phone: order.phone ?? '',
      address: { ...address },
      lines: order.lines.map((l) => ({
        variantId: l.variantId,
        code: l.variantCode,
        title: l.title,
        quantity: l.quantity,
        unitPrice: unpriced ? null : l.unitPrice,
        vatRate: !l.variantId && unknown ? null : l.vatRate,
      })),
      shipping: unpriced ? null : order.shipping,
      invoice: !!order.invoice,
      recipient: order.invoice
        ? { ...order.invoice, address: { ...order.invoice.address } }
        : { ...emptyRecipient(), name, address: { ...address } },
    });
  }

  protected hasAddress(draft: Draft): boolean {
    const { line, postalCode, city } = draft.address;
    return !!(line || postalCode || city);
  }

  /** I prezzi si salvano tutti insieme: scrivendone uno servono anche gli altri. */
  protected pricing(draft: Draft): boolean {
    return draft.lines.some((l) => l.unitPrice !== null);
  }

  protected startSearch(line: number): void {
    this.searching.update((open) => (open === line ? null : line));
    this.found.set(null);
    this.query = '';
  }

  protected search(): void {
    this.api.shopFulfillmentOrderArticles({ q: this.query.trim() }).subscribe({
      next: (articles) => this.found.set(articles),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected link(line: LineForm, article: OrderArticle): void {
    line.variantId = article.variantId;
    line.code = article.code;
    line.title = article.title;
    line.vatRate = null;
    this.searching.set(null);
  }

  protected resolveStock(unload: boolean): void {
    this.run(
      this.api.shopFulfillmentResolveMarketplaceStock({
        id: this.management().order.id,
        body: { unload },
      }),
    );
  }

  protected save(draft: Draft): void {
    const { order } = this.management();
    const priced = !order.paidAt && this.pricing(draft);
    const body: MarketplaceOrderCompletion = {
      firstName: draft.firstName,
      lastName: draft.lastName,
      email: draft.email || null,
      phone: draft.phone,
      address: this.hasAddress(draft)
        ? {
            ...draft.address,
            province: draft.address.province || null,
            country: draft.address.country.toUpperCase(),
          }
        : undefined,
      lines: priced
        ? draft.lines.map((l) => ({
            variantId: l.variantId,
            title: l.title,
            unitPrice: l.unitPrice!,
            vatRate: l.variantId ? null : l.vatRate,
          }))
        : [],
      shipping: priced ? (draft.shipping ?? 0) : null,
      invoice: !order.paidAt && draft.invoice ? this.invoice(draft.recipient) : undefined,
    };
    this.run(this.api.shopFulfillmentCompleteMarketplaceOrder({ id: order.id, body }));
  }

  private invoice(recipient: RecipientDto): MarketplaceOrderCompletion['invoice'] {
    const clean = cleanRecipient(recipient);
    return {
      name: clean.name,
      address: clean.address,
      taxCode: clean.taxCode ?? undefined,
      vatId: clean.vatId ?? undefined,
      sdiCode: clean.sdiCode ?? undefined,
      pec: clean.pec ?? undefined,
    };
  }

  private run(request: Observable<OrderManagementResponse>): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (management) => {
        this.busy.set(false);
        this.completed.emit(management);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
