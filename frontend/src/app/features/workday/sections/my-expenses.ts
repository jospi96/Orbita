import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { ExpenseReportResponse, MyExpenses as MyExpensesData } from '@core/api/generated/models';
import { PersonaleLeMieNoteSpeseService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { ExpenseDetails } from '@shared/components/expense-details/expense-details';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { EXPENSE_STATUS, expensePeriod } from '@shared/util/expense-labels';
import { formatDate, formatMoney } from '@shared/util/format';
import { Observable } from 'rxjs';
import { ExpenseEditor } from './expense-editor';

/** Trasferte e note spese di chi ha fatto l'accesso. */
@Component({
  selector: 'app-my-expenses',
  imports: [Alert, Modal, ExpenseEditor, ExpenseDetails],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (data(); as d) {
        <div class="row">
          <button class="btn btn--primary" type="button" (click)="edit(null)">
            Nuova nota spese
          </button>
        </div>
        <div class="card scroll">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Nota spese</th>
                <th scope="col">Periodo</th>
                <th scope="col">Stato</th>
                <th scope="col" class="num">Totale</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (r of d.reports; track r.id) {
                <tr>
                  <td>
                    {{ r.title }}
                    @if (r.targetLabel) {
                      <small class="muted">{{ r.targetLabel }}</small>
                    }
                  </td>
                  <td>{{ period(r) }}</td>
                  <td>
                    <span [class]="statuses[r.status].badge">{{ statuses[r.status].label }}</span>
                    @if (r.reimbursedOn) {
                      <small class="muted">Il {{ date(r.reimbursedOn) }}</small>
                    } @else if (r.reason) {
                      <small class="muted">{{ r.reason }}</small>
                    }
                  </td>
                  <td class="num">{{ money(r.total) }}</td>
                  <td class="actions">
                    @if (r.status === 'DRAFT' || r.status === 'REJECTED') {
                      <button
                        class="btn btn--small"
                        type="button"
                        [disabled]="busy()"
                        (click)="edit(r)"
                      >
                        {{ r.status === 'DRAFT' ? 'Completa' : 'Correggi' }}
                      </button>
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        [disabled]="busy()"
                        (click)="remove(r)"
                      >
                        Elimina
                      </button>
                    } @else {
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        (click)="viewing.set(r)"
                      >
                        Dettagli
                      </button>
                    }
                    @if (r.status === 'SUBMITTED') {
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        [disabled]="busy()"
                        (click)="withdraw(r)"
                      >
                        Riprendi
                      </button>
                    }
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="5" class="muted">Nessuna nota spese ancora.</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (editing()) {
          <app-modal [label]="current() ? 'Nota spese' : 'Nuova nota spese'" (closed)="close()">
            <app-expense-editor
              [report]="current()"
              [targets]="d.targets"
              [settings]="d.settings"
              (saved)="saved($event)"
            />
          </app-modal>
        }
      }
    </div>
    @if (viewing(); as r) {
      <app-modal [label]="r.title" (closed)="viewing.set(null)">
        <app-expense-details [report]="r" />
      </app-modal>
    }
  `,
  styles: `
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
  `,
})
export class MyExpenses {
  private readonly api = inject(PersonaleLeMieNoteSpeseService);

  protected readonly statuses = EXPENSE_STATUS;
  protected readonly period = expensePeriod;
  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected readonly data = signal<MyExpensesData | null>(null);
  protected readonly editing = signal(false);
  protected readonly current = signal<ExpenseReportResponse | null>(null);
  protected readonly viewing = signal<ExpenseReportResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected edit(report: ExpenseReportResponse | null): void {
    this.error.set(null);
    this.notice.set(null);
    this.current.set(report);
    this.editing.set(true);
  }

  /** Anche chiudendo senza finire: una nota salvata senza ricevuta deve comparire nell'elenco. */
  protected close(): void {
    this.editing.set(false);
    this.load();
  }

  protected saved(report: ExpenseReportResponse): void {
    this.notice.set(
      report.status === 'SUBMITTED'
        ? 'Nota spese mandata al responsabile.'
        : 'Nota spese salvata: ricordati di mandarla.',
    );
    this.close();
  }

  protected remove(report: ExpenseReportResponse): void {
    if (confirm(`Eliminare la nota spese “${report.title}” con le sue ricevute?`)) {
      this.run(this.api.myExpenseDelete({ id: report.id }), 'Nota spese eliminata.');
    }
  }

  protected withdraw(report: ExpenseReportResponse): void {
    this.run(
      this.api.myExpenseWithdraw({ id: report.id }),
      'Nota spese ripresa: ora puoi correggerla.',
    );
  }

  private run(request: Observable<unknown>, message: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.notice.set(message);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.myExpenseMine().subscribe({
      next: (data) => this.data.set(data),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
