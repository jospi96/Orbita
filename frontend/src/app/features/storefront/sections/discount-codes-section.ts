import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DiscountCodeDto } from '@core/api/generated/models';
import { NegozioOnlineScontiService } from '@core/api/generated/services';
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
  code: string;
  description: string;
  type: DiscountCodeDto['type'];
  amount: number | null;
  minSubtotal: number | null;
  from: string;
  to: string;
  maxUses: number | null;
  maxUsesPerCustomer: number | null;
  active: boolean;
}

/** Codici sconto che il cliente scrive al checkout: uno per ordine, sommato alle regole automatiche. */
@Component({
  selector: 'app-discount-codes-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="page-header">
        <h2>Codici sconto</h2>
        <button class="btn btn--primary" type="button" (click)="create()">Nuovo codice</button>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <table class="table">
        <tbody>
          @for (c of codes(); track c.id) {
            <tr>
              <td>
                <strong>{{ c.code }}</strong> · {{ value(c) }}
                @if (!c.active) {
                  <span class="badge">Disattivo</span>
                }
                <div class="muted">
                  {{ c.description ? c.description + ' · ' : '' }}Valido {{ validity(c) }}
                  @if (c.minSubtotal) {
                    · spesa minima {{ money(c.minSubtotal) }}
                  }
                </div>
                <div class="muted">
                  Usato {{ c.uses }} {{ c.uses === 1 ? 'volta' : 'volte' }}
                  @if (c.maxUses) {
                    su {{ c.maxUses }}
                  }
                  @if (c.maxUsesPerCustomer) {
                    · massimo {{ c.maxUsesPerCustomer }} per cliente
                  }
                </div>
              </td>
              <td class="actions">
                <button class="btn btn--small btn--ghost" type="button" (click)="edit(c)">
                  Modifica
                </button>
                <button class="btn btn--small btn--ghost" type="button" (click)="remove(c)">
                  Elimina
                </button>
              </td>
            </tr>
          } @empty {
            <tr>
              <td>Nessun codice sconto.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    @if (draft(); as d) {
      <form class="card stack" (ngSubmit)="save(d)">
        <h2>{{ d.id ? 'Modifica codice' : 'Nuovo codice' }}</h2>
        <div class="row">
          <label class="field"
            >Codice <input name="code" required maxlength="50" [(ngModel)]="d.code"
          /></label>
          <label class="field"
            >Descrizione (facoltativa) <input name="description" [(ngModel)]="d.description"
          /></label>
        </div>
        <div class="row">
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
          <label class="field"
            >Spesa minima € (facoltativa)
            <input name="minSubtotal" type="number" min="0" step="0.01" [(ngModel)]="d.minSubtotal"
          /></label>
        </div>
        <div class="row">
          <label class="field">Dal <input name="from" type="date" [(ngModel)]="d.from" /></label>
          <label class="field">Al <input name="to" type="date" [(ngModel)]="d.to" /></label>
          <label class="field"
            >Utilizzi in tutto <input name="maxUses" type="number" min="1" [(ngModel)]="d.maxUses"
          /></label>
          <label class="field"
            >Per cliente
            <input name="perCustomer" type="number" min="1" [(ngModel)]="d.maxUsesPerCustomer"
          /></label>
          <label class="choice">
            <input type="checkbox" name="active" [(ngModel)]="d.active" /> Attivo
          </label>
        </div>
        <p class="muted">
          Gli importi sono in euro IVA inclusa. Lasciando vuoti date e utilizzi il codice vale
          sempre e senza limiti; un ordine annullato restituisce l'utilizzo.
        </p>
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
          <button class="btn btn--ghost" type="button" (click)="draft.set(null)">Annulla</button>
        </div>
      </form>
    }
  `,
  styles: `
    .row {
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
    .card + .card {
      margin-top: 1rem;
    }
  `,
})
export class DiscountCodesSection implements OnInit {
  protected readonly money = formatMoney;
  private readonly api = inject(NegozioOnlineScontiService);

  protected readonly types: DiscountCodeDto['type'][] = ['PERCENT', 'AMOUNT', 'FREE_SHIPPING'];
  protected readonly codes = signal<DiscountCodeDto[]>([]);
  protected readonly draft = signal<Draft | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  ngOnInit(): void {
    this.load();
  }

  protected typeLabel(type: string): string {
    return DISCOUNT_TYPE_LABELS[type];
  }

  protected value(code: DiscountCodeDto): string {
    return discountValue(code.type, code.amount);
  }

  protected validity(code: DiscountCodeDto): string {
    return period(code.startsAt, code.endsAt);
  }

  protected create(): void {
    this.draft.set({
      id: null,
      code: '',
      description: '',
      type: 'PERCENT',
      amount: 10,
      minSubtotal: null,
      from: '',
      to: '',
      maxUses: null,
      maxUsesPerCustomer: null,
      active: true,
    });
  }

  protected edit(code: DiscountCodeDto): void {
    this.draft.set({
      id: code.id,
      code: code.code,
      description: code.description ?? '',
      type: code.type,
      amount: code.amount,
      minSubtotal: code.minSubtotal,
      from: toDay(code.startsAt),
      to: toDay(code.endsAt, true),
      maxUses: code.maxUses,
      maxUsesPerCustomer: code.maxUsesPerCustomer,
      active: code.active,
    });
  }

  protected save(draft: Draft): void {
    const body: DiscountCodeDto = {
      id: draft.id,
      code: draft.code,
      description: draft.description || null,
      type: draft.type,
      amount: draft.type === 'FREE_SHIPPING' ? null : Number(draft.amount),
      minSubtotal: draft.minSubtotal ? Number(draft.minSubtotal) : null,
      startsAt: dayStart(draft.from),
      endsAt: dayEnd(draft.to),
      maxUses: draft.maxUses || null,
      maxUsesPerCustomer: draft.maxUsesPerCustomer || null,
      active: draft.active,
      uses: 0,
    };
    this.busy.set(true);
    this.error.set(null);
    const request = draft.id
      ? this.api.discountAdminUpdateCode({ id: draft.id, body })
      : this.api.discountAdminCreateCode({ body });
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

  protected remove(code: DiscountCodeDto): void {
    if (!code.id) {
      return;
    }
    this.api.discountAdminDeleteCode({ id: code.id }).subscribe({
      next: () => this.load(),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private load(): void {
    this.api.discountAdminCodes().subscribe({
      next: (codes) => this.codes.set(codes),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
