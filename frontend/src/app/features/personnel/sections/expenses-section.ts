import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExpenseReportResponse } from '@core/api/generated/models';
import { PersonaleNoteSpeseService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { ExpenseDetails } from '@shared/components/expense-details/expense-details';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { EXPENSE_STATUS, expensePeriod } from '@shared/util/expense-labels';
import { formatDate, formatMoney, isoDay } from '@shared/util/format';
import { ExpenseRulesForm } from './expense-rules-form';

/** Note spese approvate da rimborsare, con le regole dell'azienda. */
@Component({
  selector: 'app-expenses-section',
  imports: [FormsModule, Alert, Modal, ExpenseDetails, ExpenseRulesForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="card stack">
        <h2>Note spese approvate</h2>
        <div class="scroll">
          <table class="table">
            <thead>
              <tr>
                <th scope="col"><span class="visually-hidden">Da rimborsare</span></th>
                <th scope="col">Persona</th>
                <th scope="col">Nota spese</th>
                <th scope="col">Periodo</th>
                <th scope="col">Stato</th>
                <th scope="col" class="num">Totale</th>
                <th scope="col" class="num">Di cui tassato</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (r of reports(); track r.id) {
                <tr>
                  <td>
                    @if (r.status === 'APPROVED') {
                      <input
                        type="checkbox"
                        [attr.aria-label]="'Rimborsa ' + r.title + ' di ' + r.employeeName"
                        [checked]="chosen().has(r.id)"
                        (change)="toggle(r.id)"
                      />
                    }
                  </td>
                  <td>{{ r.employeeName }}</td>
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
                    }
                  </td>
                  <td class="num">{{ money(r.total) }}</td>
                  <td class="num">{{ r.taxable ? money(r.taxable) : '' }}</td>
                  <td class="actions">
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="viewing.set(r)"
                    >
                      Voci e ricevute
                    </button>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="8" class="muted">Nessuna nota spese approvata.</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (chosen().size) {
          <div class="row pay">
            <label class="field">
              Data del rimborso
              <input
                type="date"
                required
                [ngModel]="paidOn()"
                (ngModelChange)="paidOn.set($event)"
              />
            </label>
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy() || !paidOn()"
              (click)="reimburse()"
            >
              Segna come rimborsate: {{ money(total()) }}
            </button>
          </div>
        }
        <p class="muted">Orbita non manda il bonifico: segna qui i rimborsi già pagati.</p>
      </div>
      <app-expense-rules-form />
    </div>
    @if (viewing(); as r) {
      <app-modal [label]="r.title" (closed)="viewing.set(null)">
        <app-expense-details [report]="r" />
      </app-modal>
    }
  `,
  styles: `
    h2,
    p {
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
    .pay {
      align-items: end;
    }
  `,
})
export class ExpensesSection {
  private readonly api = inject(PersonaleNoteSpeseService);

  protected readonly statuses = EXPENSE_STATUS;
  protected readonly period = expensePeriod;
  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected readonly reports = signal<ExpenseReportResponse[]>([]);
  protected readonly chosen = signal<ReadonlySet<string>>(new Set());
  protected readonly paidOn = signal(isoDay(new Date()));
  protected readonly viewing = signal<ExpenseReportResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly total = computed(() =>
    this.reports()
      .filter((r) => this.chosen().has(r.id))
      .reduce((sum, r) => sum + r.total, 0),
  );

  constructor() {
    this.load();
  }

  protected toggle(id: string): void {
    this.chosen.update((ids) => {
      const next = new Set(ids);
      if (!next.delete(id)) {
        next.add(id);
      }
      return next;
    });
  }

  protected reimburse(): void {
    const ids = [...this.chosen()];
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    this.api.expenseReimburse({ body: { ids, paidOn: this.paidOn() } }).subscribe({
      next: () => {
        this.busy.set(false);
        this.notice.set(
          ids.length === 1 ? 'Nota spese rimborsata.' : `${ids.length} note spese rimborsate.`,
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
    this.chosen.set(new Set());
    this.api.expensePayable().subscribe({
      next: (list) => this.reports.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
