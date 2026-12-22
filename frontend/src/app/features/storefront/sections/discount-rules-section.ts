import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  DiscountRuleDto,
  ProductCategoryResponse,
  ProductSummaryResponse,
} from '@core/api/generated/models';
import {
  CatalogoCategorieService,
  CatalogoProdottiService,
  NegozioOnlineScontiService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatMoney } from '@shared/util/format';
import {
  DISCOUNT_TYPE_LABELS,
  dayEnd,
  dayStart,
  discountValue,
  period,
  toDay,
} from './discount-dates';

interface Draft {
  id: string | null;
  name: string;
  kind: DiscountRuleDto['kind'];
  type: NonNullable<DiscountRuleDto['type']>;
  amount: number | null;
  minSubtotal: number | null;
  buyQuantity: number | null;
  payQuantity: number | null;
  productIds: string[];
  categoryIds: string[];
  from: string;
  to: string;
  position: number;
  active: boolean;
}

/**
 * Regole automatiche: "sopra X euro" (sconto o spedizione gratuita) e "compri N paghi M". Valgono
 * su tutto il catalogo o solo su prodotti e categorie scelti, e si sommano tra loro.
 */
@Component({
  selector: 'app-discount-rules-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="page-header">
        <h2>Sconti automatici</h2>
        <button class="btn btn--primary" type="button" (click)="create()">Nuova regola</button>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <table class="table">
        <tbody>
          @for (r of rules(); track r.id) {
            <tr>
              <td>
                <strong>{{ r.name }}</strong> · {{ summary(r) }}
                @if (!r.active) {
                  <span class="badge">Disattiva</span>
                }
                <div class="muted">{{ scope(r) }} · valida {{ validity(r) }}</div>
              </td>
              <td class="actions">
                <button class="btn btn--small btn--ghost" type="button" (click)="edit(r)">
                  Modifica
                </button>
                <button class="btn btn--small btn--ghost" type="button" (click)="remove(r)">
                  Elimina
                </button>
              </td>
            </tr>
          } @empty {
            <tr>
              <td>Nessuno sconto automatico.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    @if (draft(); as d) {
      <form class="card stack" (ngSubmit)="save(d)">
        <h2>{{ d.id ? 'Modifica regola' : 'Nuova regola' }}</h2>
        <div class="row">
          <label class="field">Nome <input name="name" required [(ngModel)]="d.name" /></label>
          <label class="field">
            Tipo
            <select name="kind" [(ngModel)]="d.kind">
              <option value="SPEND_THRESHOLD">Sopra una spesa minima</option>
              <option value="BUY_X_PAY_Y">Compri N paghi M</option>
            </select>
          </label>
        </div>
        @if (d.kind === 'SPEND_THRESHOLD') {
          <div class="row">
            <label class="field"
              >Spesa minima €
              <input
                name="minSubtotal"
                type="number"
                min="0.01"
                step="0.01"
                required
                [(ngModel)]="d.minSubtotal"
            /></label>
            <label class="field">
              Sconto
              <select name="type" [(ngModel)]="d.type">
                @for (t of types; track t) {
                  <option [value]="t">{{ typeLabel(t) }}</option>
                }
              </select>
            </label>
            @if (d.type !== 'FREE_SHIPPING') {
              <label class="field"
                >{{ d.type === 'PERCENT' ? 'Percentuale' : 'Importo €' }}
                <input
                  name="amount"
                  type="number"
                  min="0"
                  step="0.01"
                  required
                  [(ngModel)]="d.amount"
              /></label>
            }
          </div>
        } @else {
          <div class="row">
            <label class="field"
              >Compri <input name="buy" type="number" min="2" required [(ngModel)]="d.buyQuantity"
            /></label>
            <label class="field"
              >Paghi <input name="pay" type="number" min="1" required [(ngModel)]="d.payQuantity"
            /></label>
          </div>
          <p class="muted">I pezzi gratis sono i meno cari di ogni gruppo.</p>
        }

        <fieldset class="stack">
          <legend>Su quali articoli (nessuna scelta: tutto il catalogo)</legend>
          @if (categories().length) {
            <div class="chips">
              @for (c of categories(); track c.id) {
                <label class="choice">
                  <input
                    type="checkbox"
                    [name]="'cat-' + c.id"
                    [ngModel]="d.categoryIds.includes(c.id)"
                    (ngModelChange)="toggle(d.categoryIds, c.id, $event)"
                  />
                  {{ c.path }}
                </label>
              }
            </div>
          }
          <label class="field">
            Aggiungi un prodotto
            <select name="product" [ngModel]="''" (ngModelChange)="addProduct(d, $event)">
              <option value="">Scegli…</option>
              @for (p of products(); track p.id) {
                @if (!d.productIds.includes(p.id)) {
                  <option [value]="p.id">{{ p.title }} ({{ p.code }})</option>
                }
              }
            </select>
          </label>
          <div class="chips">
            @for (id of d.productIds; track id) {
              <span class="badge">
                {{ productName(id) }}
                <button
                  type="button"
                  class="btn btn--small btn--ghost"
                  [attr.aria-label]="'Togli ' + productName(id)"
                  (click)="toggle(d.productIds, id, false)"
                >
                  ×
                </button>
              </span>
            }
          </div>
        </fieldset>

        <div class="row">
          <label class="field">Dal <input name="from" type="date" [(ngModel)]="d.from" /></label>
          <label class="field">Al <input name="to" type="date" [(ngModel)]="d.to" /></label>
          <label class="field"
            >Ordine <input name="position" type="number" [(ngModel)]="d.position"
          /></label>
          <label class="choice">
            <input type="checkbox" name="active" [(ngModel)]="d.active" /> Attiva
          </label>
        </div>
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
          <button class="btn btn--ghost" type="button" (click)="draft.set(null)">Annulla</button>
        </div>
      </form>
    }
  `,
  styles: `
    .row,
    .chips {
      display: flex;
      gap: 0.8rem;
      flex-wrap: wrap;
      align-items: end;
    }
    .choice {
      display: flex;
      gap: 0.5rem;
      align-items: center;
    }
    fieldset {
      border: none;
      padding: 0;
    }
    .card + .card {
      margin-top: 1rem;
    }
  `,
})
export class DiscountRulesSection implements OnInit {
  private readonly api = inject(NegozioOnlineScontiService);
  private readonly categoryApi = inject(CatalogoCategorieService);
  private readonly productApi = inject(CatalogoProdottiService);

  protected readonly types: NonNullable<DiscountRuleDto['type']>[] = [
    'PERCENT',
    'AMOUNT',
    'FREE_SHIPPING',
  ];
  protected readonly rules = signal<DiscountRuleDto[]>([]);
  protected readonly categories = signal<ProductCategoryResponse[]>([]);
  protected readonly products = signal<ProductSummaryResponse[]>([]);
  protected readonly draft = signal<Draft | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  ngOnInit(): void {
    this.load();
    // Senza i permessi sul catalogo le regole valgono comunque su tutto il catalogo.
    this.categoryApi.productCategoryList().subscribe({
      next: (list) => this.categories.set(list),
      error: () => this.categories.set([]),
    });
    this.productApi.productSearch({ size: 100 }).subscribe({
      next: (page) => this.products.set(page.items),
      error: () => this.products.set([]),
    });
  }

  protected typeLabel(type: string): string {
    return DISCOUNT_TYPE_LABELS[type];
  }

  protected summary(rule: DiscountRuleDto): string {
    if (rule.kind === 'BUY_X_PAY_Y') {
      return `compri ${rule.buyQuantity} paghi ${rule.payQuantity}`;
    }
    return `${discountValue(rule.type, rule.amount)} sopra ${formatMoney(rule.minSubtotal ?? 0)}`;
  }

  protected scope(rule: DiscountRuleDto): string {
    const parts: string[] = [];
    if (rule.categoryIds.length) {
      parts.push(`${rule.categoryIds.length} categorie`);
    }
    if (rule.productIds.length) {
      parts.push(`${rule.productIds.length} prodotti`);
    }
    return parts.length ? `Su ${parts.join(' e ')}` : 'Su tutto il catalogo';
  }

  protected validity(rule: DiscountRuleDto): string {
    return period(rule.startsAt, rule.endsAt);
  }

  protected productName(id: string): string {
    return this.products().find((p) => p.id === id)?.title ?? 'Prodotto';
  }

  protected toggle(list: string[], id: string, on: boolean): void {
    const index = list.indexOf(id);
    if (on && index < 0) {
      list.push(id);
    } else if (!on && index >= 0) {
      list.splice(index, 1);
    }
    this.draft.update((d) => (d ? { ...d } : d));
  }

  protected addProduct(draft: Draft, id: string): void {
    if (id) {
      this.toggle(draft.productIds, id, true);
    }
  }

  protected create(): void {
    this.draft.set({
      id: null,
      name: '',
      kind: 'SPEND_THRESHOLD',
      type: 'PERCENT',
      amount: 10,
      minSubtotal: 50,
      buyQuantity: 3,
      payQuantity: 2,
      productIds: [],
      categoryIds: [],
      from: '',
      to: '',
      position: this.rules().length + 1,
      active: true,
    });
  }

  protected edit(rule: DiscountRuleDto): void {
    this.draft.set({
      id: rule.id,
      name: rule.name,
      kind: rule.kind,
      type: rule.type ?? 'PERCENT',
      amount: rule.amount,
      minSubtotal: rule.minSubtotal,
      buyQuantity: rule.buyQuantity ?? 3,
      payQuantity: rule.payQuantity ?? 2,
      productIds: [...rule.productIds],
      categoryIds: [...rule.categoryIds],
      from: toDay(rule.startsAt),
      to: toDay(rule.endsAt, true),
      position: rule.position,
      active: rule.active,
    });
  }

  protected save(draft: Draft): void {
    const threshold = draft.kind === 'SPEND_THRESHOLD';
    const body: DiscountRuleDto = {
      id: draft.id,
      name: draft.name,
      kind: draft.kind,
      type: threshold ? draft.type : null,
      amount: threshold && draft.type !== 'FREE_SHIPPING' ? Number(draft.amount) : null,
      minSubtotal: threshold ? Number(draft.minSubtotal) : null,
      buyQuantity: threshold ? null : Number(draft.buyQuantity),
      payQuantity: threshold ? null : Number(draft.payQuantity),
      productIds: draft.productIds,
      categoryIds: draft.categoryIds,
      startsAt: dayStart(draft.from),
      endsAt: dayEnd(draft.to),
      position: draft.position,
      active: draft.active,
    };
    this.busy.set(true);
    this.error.set(null);
    const request = draft.id
      ? this.api.discountAdminUpdateRule({ id: draft.id, body })
      : this.api.discountAdminCreateRule({ body });
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.draft.set(null);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  protected remove(rule: DiscountRuleDto): void {
    if (!rule.id) {
      return;
    }
    this.api.discountAdminDeleteRule({ id: rule.id }).subscribe({
      next: () => this.load(),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private load(): void {
    this.api.discountAdminRules().subscribe({
      next: (rules) => this.rules.set(rules),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
