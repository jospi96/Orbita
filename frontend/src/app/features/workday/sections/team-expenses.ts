import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { ExpenseReportResponse } from '@core/api/generated/models';
import { PersonaleNoteSpeseService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { ExpenseDetails } from '@shared/components/expense-details/expense-details';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { expensePeriod } from '@shared/util/expense-labels';
import { formatMoney } from '@shared/util/format';
import { ReasonDialog } from './reason-dialog';

/** Note spese del gruppo a cui rispondere. */
@Component({
  selector: 'app-team-expenses',
  imports: [Alert, Modal, ExpenseDetails, ReasonDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Note spese da approvare</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="scroll">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Persona</th>
              <th scope="col">Nota spese</th>
              <th scope="col">Periodo</th>
              <th scope="col" class="num">Totale</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (r of reports(); track r.id) {
              <tr>
                <td>{{ r.employeeName }}</td>
                <td>
                  {{ r.title }}
                  @if (r.targetLabel) {
                    <small class="muted">{{ r.targetLabel }}</small>
                  }
                  @if (r.rebillable) {
                    <small class="muted">Al cliente {{ money(r.rebillable) }}</small>
                  }
                </td>
                <td>{{ period(r) }}</td>
                <td class="num">{{ money(r.total) }}</td>
                <td class="actions">
                  <button class="btn btn--ghost btn--small" type="button" (click)="viewing.set(r)">
                    Voci e ricevute
                  </button>
                  <button
                    class="btn btn--small"
                    type="button"
                    [disabled]="busy()"
                    (click)="decide(r, true)"
                  >
                    Approva
                  </button>
                  <button
                    class="btn btn--small btn--danger"
                    type="button"
                    [disabled]="busy()"
                    (click)="rejecting.set(r)"
                  >
                    Rimanda
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">Nessuna nota spese in attesa.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (viewing(); as r) {
      <app-modal [label]="r.title" (closed)="viewing.set(null)">
        <app-expense-details [report]="r" />
      </app-modal>
    }
    @if (rejecting(); as r) {
      <app-reason-dialog
        [label]="'Rimanda la nota spese di ' + r.employeeName"
        action="Rimanda"
        (confirmed)="decide(r, false, $event)"
        (closed)="rejecting.set(null)"
      />
    }
  `,
  styles: `
    h2 {
      margin: 0;
    }
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
    td small {
      display: block;
    }
    .actions .btn + .btn {
      margin-left: 0.5rem;
    }
  `,
})
export class TeamExpenses {
  private readonly api = inject(PersonaleNoteSpeseService);

  protected readonly period = expensePeriod;
  protected readonly money = formatMoney;
  protected readonly reports = signal<ExpenseReportResponse[]>([]);
  protected readonly viewing = signal<ExpenseReportResponse | null>(null);
  protected readonly rejecting = signal<ExpenseReportResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected decide(report: ExpenseReportResponse, approved: boolean, reason = ''): void {
    this.rejecting.set(null);
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    const body = { approved, reason: reason || undefined };
    this.api.expenseDecide({ id: report.id, body }).subscribe({
      next: () => {
        this.busy.set(false);
        this.notice.set(
          `Nota spese di ${report.employeeName} ${approved ? 'approvata' : 'rimandata indietro'}.`,
        );
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.expenseToDecide().subscribe({
      next: (list) => this.reports.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
