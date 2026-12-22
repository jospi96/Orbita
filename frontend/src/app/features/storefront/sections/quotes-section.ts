import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  QuotePageResponse,
  QuoteSettingsDto,
  QuoteSummaryResponse,
} from '@core/api/generated/models';
import { NegozioOnlinePreventiviService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate, formatMoney } from '@shared/util/format';
import { quoteBadge, quoteLabel, QUOTE_STATUS_LABELS } from '@shared/util/quote-status';
import { QuoteEditor } from './quote-editor';

type Status = QuoteSummaryResponse['status'];

/** Preventivi: elenco filtrabile, editor e valori proposti per quelli nuovi. */
@Component({
  selector: 'app-quotes-section',
  imports: [FormsModule, Alert, QuoteEditor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (editing(); as id) {
      <app-quote-editor
        [quoteId]="id === 'new' ? null : id"
        [defaults]="settings()"
        (closed)="editing.set(null); load(page()?.page ?? 0)"
      />
    } @else {
      <div class="card stack">
        <div class="page-header">
          <h2>Preventivi</h2>
          <button class="btn btn--primary" type="button" (click)="editing.set('new')">
            Nuovo preventivo
          </button>
        </div>
        <form class="filters" (ngSubmit)="load(0)">
          <input name="q" placeholder="Numero, email o cognome" [(ngModel)]="q" />
          <select name="status" [(ngModel)]="status" (ngModelChange)="load(0)">
            <option value="">Tutti gli stati</option>
            @for (s of statuses; track s) {
              <option [value]="s">{{ labels[s] }}</option>
            }
          </select>
          <button class="btn btn--ghost" type="submit">Cerca</button>
        </form>
        <table class="table">
          <thead>
            <tr>
              <th>Numero</th>
              <th>Cliente</th>
              <th>Totale</th>
              <th>Valido fino al</th>
              <th>Stato</th>
            </tr>
          </thead>
          <tbody>
            @for (quote of page()?.items ?? []; track quote.id) {
              <tr class="clickable" (click)="editing.set(quote.id)">
                <td>
                  <button class="link" type="button">
                    <strong>{{ quote.number }}</strong>
                  </button>
                </td>
                <td>
                  {{ quote.customerName }}<br /><span class="muted">{{ quote.email }}</span>
                </td>
                <td>{{ money(quote.total, quote.currency) }}</td>
                <td>{{ day(quote.validUntil) }}</td>
                <td>
                  <span [class]="badge(quote)">{{ label(quote) }}</span>
                  @if (quote.extensionAsked) {
                    <span class="badge badge--warning">Chiede una proroga</span>
                  }
                  @if (quote.orderNumber) {
                    <span class="muted">ordine {{ quote.orderNumber }}</span>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5">Nessun preventivo.</td>
              </tr>
            }
          </tbody>
        </table>
        @if (page(); as p) {
          @if (p.total > p.size) {
            <div class="pager">
              <button
                class="btn btn--small"
                type="button"
                [disabled]="p.page === 0"
                (click)="load(p.page - 1)"
              >
                Precedenti
              </button>
              <span>Pagina {{ p.page + 1 }}</span>
              <button
                class="btn btn--small"
                type="button"
                [disabled]="(p.page + 1) * p.size >= p.total"
                (click)="load(p.page + 1)"
              >
                Successivi
              </button>
            </div>
          }
        }
      </div>

      @if (settings(); as s) {
        <form class="card stack settings" (ngSubmit)="saveSettings(s)" #f="ngForm">
          <h2>Valori proposti per i preventivi nuovi</h2>
          <div class="row">
            <label class="field"
              >Giorni di validità
              <input
                name="validDays"
                type="number"
                min="1"
                max="365"
                required
                [(ngModel)]="s.validDays"
            /></label>
            <label class="field"
              >Pagamento
              <select name="paymentMode" [(ngModel)]="s.paymentMode">
                <option value="PAY_NOW">Subito dal link</option>
                <option value="ACCEPT_FIRST">Il cliente accetta e paga in seguito</option>
              </select>
            </label>
            <button class="btn" type="submit" [disabled]="!f.valid">Salva</button>
          </div>
          @if (saved()) {
            <p class="muted" role="status">Salvato.</p>
          }
        </form>
      }
    }
  `,
  styles: `
    .filters {
      display: flex;
      gap: 0.6rem;
      flex-wrap: wrap;
    }
    .filters > input {
      flex: 1 1 16rem;
      width: auto;
    }
    .filters > select {
      width: auto;
    }
    .clickable {
      cursor: pointer;
    }
    .link {
      padding: 0;
      border: 0;
      background: none;
      color: inherit;
      font: inherit;
      cursor: pointer;
    }
    .pager {
      display: flex;
      gap: 1rem;
      align-items: center;
      justify-content: center;
    }
    .settings {
      margin-top: 1rem;
    }
  `,
})
export class QuotesSection implements OnInit {
  private readonly api = inject(NegozioOnlinePreventiviService);

  protected readonly page = signal<QuotePageResponse | null>(null);
  protected readonly settings = signal<QuoteSettingsDto | null>(null);
  /** Preventivo aperto nell'editor; `new` per uno nuovo. */
  protected readonly editing = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly saved = signal(false);
  protected readonly labels = QUOTE_STATUS_LABELS;
  protected readonly statuses = Object.keys(QUOTE_STATUS_LABELS) as Status[];
  protected readonly label = quoteLabel;
  protected readonly badge = quoteBadge;
  protected readonly money = formatMoney;
  protected readonly day = formatDate;
  protected q = '';
  protected status: Status | '' = '';

  ngOnInit(): void {
    this.load(0);
    this.api.quoteAdminSettings().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected load(page: number): void {
    this.api
      .quoteAdminList({
        q: this.q || undefined,
        status: this.status || undefined,
        page,
        size: 20,
      })
      .subscribe({
        next: (result) => this.page.set(result),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }

  protected saveSettings(settings: QuoteSettingsDto): void {
    this.saved.set(false);
    this.api.quoteAdminUpdateSettings({ body: settings }).subscribe({
      next: () => this.saved.set(true),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
