import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ReturnOptionsResponse, ShopReturnResponse } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { RETURN_STATUS_LABELS } from '@shared/util/return-status';
import { ShopState } from './shop.state';

const REASONS = [
  'Ho cambiato idea',
  'Taglia o misura sbagliata',
  'Articolo difettoso o rovinato',
  'Articolo diverso da quello ordinato',
  'Altro',
];

/** Resi di un ordine: quelli gia' chiesti e il modulo per chiederne uno. */
@Component({
  selector: 'app-shop-returns',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (options(); as o) {
      @if (o.allowed || o.returns.length) {
        <div class="card stack">
          <h2>Resi</h2>
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          @for (r of o.returns; track r.id) {
            <div>
              <strong>{{ r.number }}</strong> · {{ label(r.status) }}
              @for (l of r.lines; track l.orderLine) {
                <div class="muted">{{ l.quantity }} × {{ l.title }}</div>
              }
              @if (r.companyNote) {
                <p>{{ r.companyNote }}</p>
              }
              @if (r.status === 'APPROVED' && o.instructions) {
                <p class="instructions">{{ o.instructions }}</p>
              }
            </div>
          }
          @if (o.allowed && !open()) {
            <p class="muted">
              @if (o.until) {
                Puoi chiedere il reso fino al {{ date(o.until) }}.
              }
            </p>
            <div>
              <button class="btn btn--ghost" type="button" (click)="open.set(true)">
                Chiedi un reso
              </button>
            </div>
          }
          @if (o.allowed && open()) {
            <form class="stack" (ngSubmit)="send(o)">
              @for (l of o.lines; track l.orderLine) {
                <label class="field"
                  >{{ l.title }} {{ l.label ? '(' + l.label + ')' : '' }}: pezzi da rendere (fino a
                  {{ l.quantity }})
                  <input
                    type="number"
                    min="0"
                    [max]="l.quantity"
                    [name]="'line-' + l.orderLine"
                    [(ngModel)]="quantities[l.orderLine]"
                /></label>
              }
              <label class="field"
                >Motivo
                <select name="reason" [(ngModel)]="reason">
                  @for (r of reasons; track r) {
                    <option [value]="r">{{ r }}</option>
                  }
                </select>
              </label>
              <label class="field"
                >Vuoi aggiungere qualcosa? (facoltativo)
                <textarea name="note" rows="2" maxlength="1000" [(ngModel)]="note"></textarea>
              </label>
              <div class="actions">
                <button class="btn btn--primary" type="submit" [disabled]="busy()">
                  Invia la richiesta
                </button>
                <button class="btn btn--ghost" type="button" (click)="open.set(false)">
                  Annulla
                </button>
              </div>
            </form>
          }
        </div>
      }
    }
  `,
  styles: `
    .instructions {
      white-space: pre-line;
    }
    .card {
      margin-bottom: 1rem;
    }
  `,
})
export class ShopReturns {
  private readonly api = inject(NegozioOnlineService);
  private readonly shop = inject(ShopState);

  readonly token = input.required<string>();
  protected readonly options = signal<ReturnOptionsResponse | null>(null);
  protected readonly open = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly reasons = REASONS;
  protected quantities: Record<number, number> = {};
  protected reason = REASONS[0];
  protected note = '';

  constructor() {
    effect(() => {
      const token = this.token();
      untracked(() =>
        this.api.publicShopReturns({ token }).subscribe({
          next: (options) => this.options.set(options),
          error: (e: unknown) => this.error.set(problemMessage(e)),
        }),
      );
    });
  }

  protected label(status: ShopReturnResponse['status']): string {
    return RETURN_STATUS_LABELS[status];
  }

  protected send(options: ReturnOptionsResponse): void {
    const lines = options.lines
      .map((l) => ({ orderLine: l.orderLine, quantity: Number(this.quantities[l.orderLine]) || 0 }))
      .filter((l) => l.quantity > 0);
    if (!lines.length) {
      this.error.set('Indica quanti pezzi vuoi rendere');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.api
      .publicShopRequestReturn({
        token: this.token(),
        body: { reason: this.reason, note: this.note || undefined, lines },
      })
      .subscribe({
        next: (updated) => {
          this.busy.set(false);
          this.open.set(false);
          this.quantities = {};
          this.note = '';
          this.options.set(updated);
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }

  protected date(iso: string): string {
    return new Intl.DateTimeFormat(this.shop.language() ?? 'it', { dateStyle: 'long' }).format(
      new Date(iso),
    );
  }
}
