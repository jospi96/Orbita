import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MySlip } from '@core/api/generated/models';
import { IMieiCedoliniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { formatMoney, formatMonth } from '@shared/util/format';
import { kindSuffix } from '@shared/util/slip-labels';

/** I cedolini pubblicati di chi ha fatto l'accesso. */
@Component({
  selector: 'app-my-payslips',
  imports: [Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (slips(); as list) {
        <div class="card scroll">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Mese</th>
                <th scope="col" class="num">Lordo</th>
                <th scope="col" class="num">Netto</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (s of list; track s.month + s.kind) {
                <tr>
                  <td>
                    {{ monthName(s.month) }}{{ suffix(s.kind) }}
                    @if (!s.official) {
                      <small class="muted">Prova, senza valore ufficiale</small>
                    }
                  </td>
                  <td class="num">{{ money(s.gross) }}</td>
                  <td class="num">
                    <strong>{{ money(s.net) }}</strong>
                  </td>
                  <td>
                    <button class="btn btn--small" type="button" (click)="download(s)">
                      Scarica PDF
                    </button>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="4" class="muted">
                    Nessun cedolino pubblicato: li trovi qui quando l’azienda chiude il mese.
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
  styles: `
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
      font-variant-numeric: tabular-nums;
    }
    small {
      display: block;
    }
  `,
})
export class MyPayslips {
  private readonly downloads = inject(Downloads);

  protected readonly money = formatMoney;
  protected readonly monthName = formatMonth;
  protected readonly suffix = kindSuffix;
  protected readonly slips = signal<MySlip[] | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    inject(IMieiCedoliniService)
      .myPayslipMine()
      .subscribe({
        next: (slips) => this.slips.set(slips),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }

  protected download(slip: MySlip): void {
    this.downloads
      .save(`/api/v1/payroll/mine/${slip.month}/pdf?kind=${slip.kind}`)
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }
}
