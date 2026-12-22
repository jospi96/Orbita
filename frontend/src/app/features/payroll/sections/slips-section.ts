import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { PayrollMonthResponse, SlipSummary } from '@core/api/generated/models';
import { CedoliniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { formatMoney, formatMonth } from '@shared/util/format';
import { monthToClose } from '@shared/util/months';
import { kindSuffix } from '@shared/util/slip-labels';
import { MonthStatus } from './month-status';
import { ProfileForm } from './profile-form';
import { SlipDetail } from './slip-detail';

/** Cedolini di un mese: totali di ognuno, avvisi e dettaglio. */
@Component({
  selector: 'app-slips-section',
  imports: [MonthStatus, Alert, Modal, SlipDetail, ProfileForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (state(); as s) {
        @if (!s.official) {
          <app-alert tone="info">
            Cedolini di prova, senza valore ufficiale: confrontali con le paghe attuali e fai
            verificare le regole da un consulente del lavoro prima di usarli.
          </app-alert>
        }
      }
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="card stack">
        <label class="field month">
          Mese
          <input type="month" #m [value]="month()" (change)="setMonth(m.value)" />
        </label>
        <app-month-status
          [month]="day()"
          [empty]="!slips().length"
          (changed)="stateChanged($event)"
        />
        <div class="scroll" [attr.aria-busy]="loading()">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Persona</th>
                <th scope="col" class="num">Lordo</th>
                <th scope="col" class="num">Contributi</th>
                <th scope="col" class="num">IRPEF</th>
                <th scope="col" class="num">Netto</th>
                <th scope="col" class="num">Costo azienda</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (s of slips(); track s.employeeId + s.kind) {
                <tr>
                  <td>
                    {{ s.employeeName }}{{ kindSuffix(s.kind) }}
                    <small class="muted">{{ s.agreementName }}</small>
                    @for (w of s.warnings; track w) {
                      <small class="warning">{{ w }}</small>
                    }
                  </td>
                  <td class="num">{{ money(s.totals.gross) }}</td>
                  <td class="num">{{ money(s.totals.contributions) }}</td>
                  <td class="num">{{ money(s.totals.netTax) }}</td>
                  <td class="num">
                    <strong>{{ money(s.totals.net) }}</strong>
                  </td>
                  <td class="num">{{ money(s.totals.companyCost) }}</td>
                  <td class="actions">
                    <button class="btn btn--small" type="button" (click)="open.set(s)">Apri</button>
                    @if (s.kind === 'ORDINARY') {
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        (click)="profile.set(s)"
                      >
                        Dati fiscali
                      </button>
                    }
                  </td>
                </tr>
              } @empty {
                @if (!loading()) {
                  <tr>
                    <td colspan="7" class="muted">
                      Nessun dipendente con un contratto in questo mese.
                    </td>
                  </tr>
                }
              }
            </tbody>
            @if (slips().length > 1) {
              <tfoot>
                <tr>
                  <td><strong>Totale</strong></td>
                  @for (t of totals(); track $index) {
                    <td class="num">
                      <strong>{{ money(t) }}</strong>
                    </td>
                  }
                  <td></td>
                </tr>
              </tfoot>
            }
          </table>
        </div>
      </div>
    </div>
    @if (open(); as s) {
      <app-modal
        [label]="s.employeeName + ', ' + monthLabel() + kindSuffix(s.kind)"
        (closed)="close()"
      >
        <app-slip-detail
          [month]="day()"
          [employeeId]="s.employeeId"
          [kind]="s.kind"
          [closed]="state()?.state !== 'OPEN'"
        />
      </app-modal>
    }
    @if (profile(); as s) {
      <app-modal [label]="'Dati fiscali di ' + s.employeeName" (closed)="close()">
        <app-profile-form [year]="year()" [employeeId]="s.employeeId" (saved)="close()" />
      </app-modal>
    }
  `,
  styles: `
    .month {
      max-width: 14rem;
    }
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
      font-variant-numeric: tabular-nums;
    }
    td small {
      display: block;
    }
    .warning {
      color: var(--color-warning, #8a5a00);
    }
    .actions .btn + .btn {
      margin-left: 0.5rem;
    }
  `,
})
export class SlipsSection {
  private readonly api = inject(CedoliniService);

  protected readonly money = formatMoney;
  protected readonly kindSuffix = kindSuffix;
  protected readonly month = signal(monthToClose(new Date()));
  protected readonly slips = signal<SlipSummary[]>([]);
  protected readonly open = signal<SlipSummary | null>(null);
  protected readonly profile = signal<SlipSummary | null>(null);
  protected readonly state = signal<PayrollMonthResponse | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly day = computed(() => `${this.month()}-01`);
  protected readonly year = computed(() => Number(this.month().slice(0, 4)));
  protected readonly monthLabel = computed(() => formatMonth(this.day()));
  protected readonly totals = computed(() =>
    (['gross', 'contributions', 'netTax', 'net', 'companyCost'] as const).map((key) =>
      this.slips().reduce((sum, s) => sum + s.totals[key], 0),
    ),
  );

  constructor() {
    this.load();
  }

  protected setMonth(month: string): void {
    if (month) {
      this.month.set(month);
      this.load();
    }
  }

  /** Alla chiusura e alla riapertura i cedolini possono cambiare. */
  protected stateChanged(state: PayrollMonthResponse): void {
    const before = this.state();
    this.state.set(state);
    if (before?.month === state.month && before.state !== state.state) {
      this.load();
    }
  }

  /** Voci e dati fiscali cambiano i totali: alla chiusura si ricarica. */
  protected close(): void {
    this.open.set(null);
    this.profile.set(null);
    this.load();
  }

  private load(): void {
    const month = this.day();
    this.loading.set(true);
    this.error.set(null);
    this.api.payslipMonth({ month }).subscribe({
      next: (slips) => {
        if (month === this.day()) {
          this.slips.set(slips);
          this.loading.set(false);
        }
      },
      error: (e: unknown) => {
        this.slips.set([]);
        this.loading.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
