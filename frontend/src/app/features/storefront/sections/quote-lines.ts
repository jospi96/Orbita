import { ChangeDetectionStrategy, Component, inject, input, model, signal } from '@angular/core';
import { ControlContainer, FormsModule, NgForm } from '@angular/forms';
import { QuoteArticle, QuoteLineResponse } from '@core/api/generated/models';
import { NegozioOnlinePreventiviService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatMoney } from '@shared/util/format';

/** Riga di preventivo mentre l'operatore la scrive. */
export interface QuoteLineForm {
  variantId: string | null;
  code: string;
  title: string;
  label: string;
  quantity: number;
  listPrice: number;
  discountPercent: number;
  shipping: number;
  vatRate: number;
  physical: boolean;
  toOrder: boolean;
  unitCost: number | null;
}

export function lineForm(line: QuoteLineResponse): QuoteLineForm {
  return { ...line, label: line.label ?? '' };
}

/** Prezzo di un pezzo tolto lo sconto, arrotondato al centesimo come fa il server. */
export function unitPrice(line: QuoteLineForm): number {
  return Math.round((line.listPrice || 0) * (100 - (line.discountPercent || 0))) / 100;
}

export function lineTotal(line: QuoteLineForm): number {
  return unitPrice(line) * (line.quantity || 0);
}

/** Righe di un preventivo: articoli del catalogo o righe libere, con prezzo, sconto e spedizione. */
@Component({
  selector: 'app-quote-lines',
  imports: [FormsModule, Alert],
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @for (line of lines(); track line; let i = $index) {
      <fieldset class="line stack" [disabled]="disabled()">
        <div class="row head">
          <label class="field grow"
            >{{ line.variantId ? 'Articolo ' + line.code : 'Riga libera' }}
            <input
              [name]="'title' + i"
              required
              maxlength="200"
              placeholder="Descrizione"
              [(ngModel)]="line.title"
              (ngModelChange)="touch()"
          /></label>
          @if (line.variantId) {
            @if (line.label) {
              <span class="muted">{{ line.label }}</span>
            }
          } @else {
            <label class="field"
              >Codice (facoltativo)
              <input
                [name]="'code' + i"
                maxlength="64"
                [(ngModel)]="line.code"
                (ngModelChange)="touch()"
            /></label>
          }
          <button class="btn btn--small btn--ghost" type="button" (click)="remove(line)">
            Togli
          </button>
        </div>
        <div class="numbers">
          <label class="field"
            >Pezzi
            <input
              [name]="'quantity' + i"
              type="number"
              min="1"
              max="99999"
              step="1"
              required
              [(ngModel)]="line.quantity"
              (ngModelChange)="touch()"
          /></label>
          <label class="field"
            >Prezzo
            <input
              [name]="'listPrice' + i"
              type="number"
              min="0"
              step="0.01"
              required
              [(ngModel)]="line.listPrice"
              (ngModelChange)="touch()"
          /></label>
          <label class="field"
            >Sconto %
            <input
              [name]="'discount' + i"
              type="number"
              min="0"
              max="100"
              step="0.01"
              required
              [(ngModel)]="line.discountPercent"
              (ngModelChange)="touch()"
          /></label>
          @if (line.physical) {
            <label class="field"
              >Spedizione
              <input
                [name]="'shipping' + i"
                type="number"
                min="0"
                step="0.01"
                required
                [(ngModel)]="line.shipping"
                (ngModelChange)="touch()"
            /></label>
          }
          @if (!line.variantId) {
            <label class="field"
              >IVA %
              <input
                [name]="'vatRate' + i"
                type="number"
                min="0"
                max="100"
                step="0.01"
                required
                [(ngModel)]="line.vatRate"
                (ngModelChange)="touch()"
            /></label>
            <label class="field"
              >Costo (EUR)
              <input
                [name]="'unitCost' + i"
                type="number"
                min="0"
                step="0.0001"
                [(ngModel)]="line.unitCost"
                (ngModelChange)="touch()"
            /></label>
          }
          <div class="total">
            <span class="muted">Totale riga</span>
            <strong>{{ money(total(line)) }}</strong>
          </div>
        </div>
        @if (!line.variantId) {
          <div class="row">
            <label class="check">
              <input
                type="checkbox"
                [name]="'physical' + i"
                [(ngModel)]="line.physical"
                (ngModelChange)="touch()"
              />
              Va consegnato
            </label>
            <label class="check">
              <input
                type="checkbox"
                [name]="'toOrder' + i"
                [(ngModel)]="line.toOrder"
                (ngModelChange)="touch()"
              />
              Al pagamento, mettilo tra gli articoli da ordinare
            </label>
          </div>
        }
      </fieldset>
    } @empty {
      <p class="muted">Cerca un articolo del catalogo o aggiungi una riga libera.</p>
    }

    @if (!disabled()) {
      <div class="row">
        <label class="field grow"
          >Aggiungi un articolo
          <input
            name="articleSearch"
            type="search"
            placeholder="Codice o nome"
            [ngModelOptions]="{ standalone: true }"
            [(ngModel)]="query"
            (keydown.enter)="$event.preventDefault(); search()"
        /></label>
        <button class="btn" type="button" (click)="search()">Cerca</button>
        <button class="btn" type="button" (click)="addFree()">Riga libera</button>
      </div>
      @if (found(); as articles) {
        <table class="table">
          <tbody>
            @for (a of articles; track a.variantId) {
              <tr>
                <td>
                  <strong>{{ a.code }}</strong>
                  <div>{{ a.title }}{{ a.label ? ' · ' + a.label : '' }}</div>
                </td>
                <td>
                  {{ money(a.price) }}
                  @if (a.averageCost !== null) {
                    <div class="muted">costo medio {{ euro(a.averageCost) }}</div>
                  }
                </td>
                <td>{{ a.available === null ? 'Sempre disponibile' : a.available + ' pezzi' }}</td>
                <td class="actions">
                  <button class="btn btn--small" type="button" (click)="add(a)">Aggiungi</button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td>Nessun articolo trovato.</td>
              </tr>
            }
          </tbody>
        </table>
      }
    }
  `,
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: 1rem;
    }
    .line {
      padding-bottom: 1rem;
      border-bottom: 1px solid var(--color-border);
      min-width: 0;
    }
    .head {
      align-items: end;
    }
    .grow {
      flex: 1 1 16rem;
    }
    .numbers {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(7rem, 1fr));
      gap: 0.75rem;
    }
    .total {
      display: grid;
      gap: 0.35rem;
      font-size: 0.875rem;
      text-align: right;
      font-variant-numeric: tabular-nums;
    }
    .total strong {
      font-size: 1rem;
      line-height: var(--control-height);
    }
  `,
})
export class QuoteLines {
  private readonly api = inject(NegozioOnlinePreventiviService);

  readonly lines = model.required<QuoteLineForm[]>();
  readonly currency = input.required<string>();
  readonly disabled = input(false);

  protected readonly found = signal<QuoteArticle[] | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly total = lineTotal;
  protected query = '';

  protected money(amount: number): string {
    return formatMoney(amount, this.currency());
  }

  protected euro(amount: number): string {
    return formatMoney(amount, 'EUR');
  }

  /** Le righe si modificano sul posto: un elenco nuovo avvisa chi mostra i totali. */
  protected touch(): void {
    this.lines.update((lines) => [...lines]);
  }

  protected remove(line: QuoteLineForm): void {
    this.lines.update((lines) => lines.filter((other) => other !== line));
  }

  protected search(): void {
    this.error.set(null);
    this.api
      .quoteAdminArticles({ q: this.query || undefined, currency: this.currency() })
      .subscribe({
        next: (articles) => this.found.set(articles),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }

  protected add(article: QuoteArticle): void {
    this.found.set(null);
    this.query = '';
    this.append({
      variantId: article.variantId,
      code: article.code,
      title: article.title,
      label: article.label,
      listPrice: article.price,
      vatRate: article.vatRate,
      physical: article.physical,
      toOrder: false,
    });
  }

  protected addFree(): void {
    this.append({
      variantId: null,
      code: '',
      title: '',
      label: '',
      listPrice: 0,
      vatRate: 22,
      physical: true,
      toOrder: true,
    });
  }

  private append(
    line: Omit<QuoteLineForm, 'quantity' | 'discountPercent' | 'shipping' | 'unitCost'>,
  ): void {
    this.lines.update((lines) => [
      ...lines,
      { ...line, quantity: 1, discountPercent: 0, shipping: 0, unitCost: null },
    ]);
  }
}
