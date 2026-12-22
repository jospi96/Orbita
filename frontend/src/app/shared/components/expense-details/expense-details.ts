import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { ExpenseItemResponse, ExpenseReportResponse } from '@core/api/generated/models';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { expenseKind, expensePeriod, needsTraceablePayment } from '@shared/util/expense-labels';
import { formatDate, formatMoney, formatNumber } from '@shared/util/format';

/** Tutte le voci di una nota spese, con le ricevute da scaricare. */
@Component({
  selector: 'app-expense-details',
  imports: [Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let r = report();
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <p class="muted">
        {{ r.employeeName }}, {{ period(r) }}{{ r.destination ? ', ' + r.destination : '' }}
        @if (r.targetLabel) {
          <br />Commessa: {{ r.targetLabel }}
        }
      </p>
      <div class="scroll">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Giorno</th>
              <th scope="col">Spesa</th>
              <th scope="col">Ricevuta</th>
              <th scope="col" class="num">Importo</th>
            </tr>
          </thead>
          <tbody>
            @for (x of r.items; track x.id) {
              <tr>
                <td>{{ date(x.day) }}</td>
                <td>
                  {{ x.description }}
                  <small class="muted">
                    {{ kind(x.kind) }}{{ x.km ? ', ' + number(x.km) + ' km' : ''
                    }}{{ x.rebillable ? ', da riaddebitare al cliente' : ''
                    }}{{ cash(x) ? ', in contanti' : '' }}
                  </small>
                </td>
                <td>
                  @if (x.receiptName) {
                    <button class="btn btn--ghost btn--small" type="button" (click)="open(x)">
                      {{ x.receiptName }}
                    </button>
                  }
                </td>
                <td class="num">{{ money(x.amount) }}</td>
              </tr>
            }
            @if (r.allowance) {
              <tr>
                <td></td>
                <td colspan="2">
                  Indennità di trasferta, {{ number(r.allowanceDays) }}
                  {{ r.allowanceDays === 1 ? 'giorno' : 'giorni' }}
                </td>
                <td class="num">{{ money(r.allowance) }}</td>
              </tr>
            }
          </tbody>
          <tfoot>
            <tr>
              <td colspan="3"><strong>Totale da rimborsare</strong></td>
              <td class="num">
                <strong>{{ money(r.total) }}</strong>
              </td>
            </tr>
          </tfoot>
        </table>
      </div>
      @if (r.taxable) {
        <p class="muted">
          Di cui {{ money(r.taxable) }} tassati come stipendio, perché sopra i limiti di esenzione o
          pagati in contanti.
        </p>
      }
      @if (r.reason) {
        <p>Motivo della risposta: {{ r.reason }}</p>
      }
    </div>
  `,
  styles: `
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
  `,
})
export class ExpenseDetails {
  private readonly downloads = inject(Downloads);

  readonly report = input.required<ExpenseReportResponse>();

  protected readonly error = signal<string | null>(null);
  protected readonly period = expensePeriod;
  protected readonly kind = expenseKind;
  protected readonly date = formatDate;
  protected readonly money = formatMoney;
  protected readonly number = formatNumber;

  protected cash(item: ExpenseItemResponse): boolean {
    return !item.traceable && needsTraceablePayment(item.kind, this.report().area);
  }

  protected open(item: ExpenseItemResponse): void {
    this.error.set(null);
    this.downloads
      .save(`/api/v1/workforce/expenses/${this.report().id}/items/${item.id}/receipt`)
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }
}
