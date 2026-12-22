import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';
import { PayrollMonthResponse, SlipDifference } from '@core/api/generated/models';
import { ChiusuraCedoliniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { formatDateTime, formatMoney, formatMonth } from '@shared/util/format';
import { Observable } from 'rxjs';

const STATES: Record<PayrollMonthResponse['state'], { label: string; badge: string }> = {
  OPEN: { label: 'Aperto', badge: 'badge badge--warning' },
  CLOSED: { label: 'Chiuso', badge: 'badge' },
  PUBLISHED: { label: 'Pubblicato ai dipendenti', badge: 'badge badge--success' },
};

/** A che punto è il mese dei cedolini: chiusura, pubblicazione, documenti e correzioni. */
@Component({
  selector: 'app-month-status',
  imports: [Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (notice(); as message) {
      <app-alert tone="success">{{ message }}</app-alert>
    }
    @if (state(); as s) {
      <div class="row">
        <span [class]="states[s.state].badge">{{ states[s.state].label }}</span>
        <span class="muted">
          {{ s.official ? 'Mese ufficiale' : 'Mese di prova' }}{{ detail(s) }}
        </span>
      </div>
      <div class="row">
        @if (s.state === 'OPEN') {
          <button
            class="btn btn--primary"
            type="button"
            [disabled]="busy() || s.blocked !== null || empty()"
            (click)="close()"
          >
            Chiudi il mese
          </button>
        }
        @if (s.state === 'CLOSED') {
          <button class="btn btn--primary" type="button" [disabled]="busy()" (click)="publish()">
            Pubblica ai dipendenti
          </button>
        }
        @if (s.reopenable) {
          <button class="btn" type="button" [disabled]="busy()" (click)="reopen()">
            Riapri il mese
          </button>
        }
        @if (s.state !== 'OPEN') {
          <button class="btn" type="button" (click)="download('register')">
            Libro unico (PDF)
          </button>
          <button class="btn" type="button" [disabled]="busy()" (click)="check()">
            Cerca differenze
          </button>
        }
        <button
          class="btn"
          type="button"
          [disabled]="empty()"
          (click)="download('totals/export?format=XLSX')"
        >
          Totali in Excel
        </button>
        <button
          class="btn"
          type="button"
          [disabled]="empty()"
          (click)="download('totals/export?format=CSV')"
        >
          Totali in CSV
        </button>
      </div>
    }
    @if (differences(); as found) {
      @if (found.length) {
        <div class="stack">
          <p>
            Dopo la chiusura sono cambiati ore, assenze, contratti o regole. Il mese chiuso resta
            com’è: la differenza si aggiunge al primo mese aperto.
          </p>
          <div class="scroll">
            <table class="table">
              <thead>
                <tr>
                  <th scope="col">Persona</th>
                  <th scope="col" class="num">Lordo chiuso</th>
                  <th scope="col" class="num">Lordo di adesso</th>
                  <th scope="col" class="num">Già corretto</th>
                  <th scope="col" class="num">Differenza</th>
                </tr>
              </thead>
              <tbody>
                @for (d of found; track d.employeeId) {
                  <tr>
                    <td>{{ d.employeeName }}</td>
                    <td class="num">{{ money(d.closedGross) }}</td>
                    <td class="num">{{ money(d.newGross) }}</td>
                    <td class="num">{{ money(d.corrected) }}</td>
                    <td class="num">
                      <strong>{{ money(d.difference) }}</strong>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <div class="row">
            <button class="btn btn--primary" type="button" [disabled]="busy()" (click)="correct()">
              Aggiungi al primo mese aperto
            </button>
          </div>
        </div>
      } @else {
        <app-alert tone="success">Nessuna differenza: il mese chiuso è ancora corretto.</app-alert>
      }
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: 0.75rem;
    }
    p {
      margin: 0;
    }
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
      font-variant-numeric: tabular-nums;
    }
  `,
})
export class MonthStatus {
  private readonly api = inject(ChiusuraCedoliniService);
  private readonly downloads = inject(Downloads);

  /** Primo giorno del mese. */
  readonly month = input.required<string>();
  /** Vero se nel mese non ci sono cedolini. */
  readonly empty = input(false);
  /** Stato appena letto o cambiato. */
  readonly changed = output<PayrollMonthResponse>();

  protected readonly states = STATES;
  protected readonly money = formatMoney;
  protected readonly state = signal<PayrollMonthResponse | null>(null);
  protected readonly differences = signal<SlipDifference[] | null>(null);
  protected readonly busy = signal(false);
  protected readonly notice = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    effect(() => {
      const month = this.month();
      untracked(() => {
        this.differences.set(null);
        this.run(this.api.payrollMonthState({ month }), null);
      });
    });
  }

  protected detail(state: PayrollMonthResponse): string {
    if (state.closedAt) {
      const by = state.closedBy ? ` da ${state.closedBy}` : '';
      return `, chiuso il ${formatDateTime(state.closedAt)}${by}`;
    }
    return state.blocked ? `. ${state.blocked}.` : '';
  }

  protected close(): void {
    const question = this.state()?.official
      ? 'I cedolini diventano ufficiali e non si possono più cambiare. Hai controllato gli avvisi?'
      : 'I cedolini di prova del mese non cambiano più. Continuare?';
    if (confirm(question)) {
      this.run(this.api.payrollMonthClose(this.key()), 'Mese chiuso');
    }
  }

  protected publish(): void {
    if (confirm('Ogni dipendente vedrà il proprio cedolino e il mese non si potrà più riaprire.')) {
      this.run(this.api.payrollMonthPublish(this.key()), 'Cedolini pubblicati');
    }
  }

  protected reopen(): void {
    if (confirm('Annullare la chiusura? I cedolini tornano a seguire i dati di adesso.')) {
      this.run(this.api.payrollMonthReopen(this.key()), 'Mese riaperto');
    }
  }

  protected check(): void {
    this.compare(this.api.payrollMonthDifferences(this.key()), null);
  }

  protected correct(): void {
    this.compare(
      this.api.payrollMonthCorrect(this.key()),
      'Differenze aggiunte al primo mese aperto. Restano solo quelle di chi non ha più un cedolino.',
    );
  }

  protected download(path: string): void {
    this.downloads
      .save(`/api/v1/payroll/months/${this.month()}/${path}`)
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }

  private key(): { month: string } {
    return { month: this.month() };
  }

  private run(request: Observable<PayrollMonthResponse>, notice: string | null): void {
    this.start();
    request.subscribe({
      next: (state) => {
        this.busy.set(false);
        if (state.month !== this.month()) {
          return;
        }
        this.state.set(state);
        this.differences.set(null);
        this.notice.set(notice && `${notice}: ${formatMonth(state.month)}.`);
        this.changed.emit(state);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private compare(request: Observable<SlipDifference[]>, notice: string | null): void {
    this.start();
    request.subscribe({
      next: (found) => {
        this.busy.set(false);
        this.differences.set(notice && !found.length ? null : found);
        this.notice.set(notice);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private start(): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
  }

  private fail(e: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(e));
  }
}
