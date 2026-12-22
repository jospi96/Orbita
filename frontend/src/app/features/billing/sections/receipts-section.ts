import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ReceiptRegisterResponse, VatSummaryResponse } from '@core/api/generated/models';
import { FatturazioneService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { formatDate, formatMoney, isoDay } from '@shared/util/format';

/** Registro dei corrispettivi del periodo e file per il commercialista. */
@Component({
  selector: 'app-receipts-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Corrispettivi e file per il commercialista</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <form class="row period" (ngSubmit)="load()">
        <label class="field"
          >Dal <input name="from" type="date" required [(ngModel)]="from"
        /></label>
        <label class="field">Al <input name="to" type="date" required [(ngModel)]="to" /></label>
        <button class="btn btn--primary" type="submit">Mostra</button>
      </form>
      <div class="actions">
        <button class="btn btn--ghost" type="button" (click)="save(paths.receipts)">
          Corrispettivi (CSV)
        </button>
        <button class="btn btn--ghost" type="button" (click)="save(paths.documents)">
          Fatture (CSV)
        </button>
        <button class="btn btn--ghost" type="button" (click)="save(paths.xml)">
          File XML (zip)
        </button>
      </div>
      @if (register(); as r) {
        <table class="table">
          <thead>
            <tr>
              <th>Giorno</th>
              <th>Operazioni</th>
              <th>Per aliquota, IVA compresa</th>
              <th>Totale</th>
            </tr>
          </thead>
          <tbody>
            @for (d of r.days; track d.date) {
              <tr>
                <td>{{ date(d.date) }}</td>
                <td>{{ d.operations }}</td>
                <td>
                  @for (v of d.vat; track $index) {
                    <div>{{ rate(v) }}: {{ money(v.taxable + v.vat, 'EUR') }}</div>
                  }
                </td>
                <td>{{ money(d.total, 'EUR') }}</td>
              </tr>
            } @empty {
              <tr>
                <td colspan="4">Nessun corrispettivo nel periodo.</td>
              </tr>
            }
          </tbody>
          @if (r.days.length) {
            <tfoot>
              @for (v of r.vat; track $index) {
                <tr>
                  <td colspan="3">
                    {{ rate(v) }}: imponibile {{ money(v.taxable, 'EUR') }}, imposta
                    {{ money(v.vat, 'EUR') }}
                  </td>
                  <td>{{ money(v.taxable + v.vat, 'EUR') }}</td>
                </tr>
              }
              <tr>
                <td colspan="3"><strong>Totale del periodo</strong></td>
                <td>
                  <strong>{{ money(r.total, 'EUR') }}</strong>
                </td>
              </tr>
            </tfoot>
          }
        </table>
      }
    </div>
  `,
  styles: `
    .period {
      align-items: end;
    }
  `,
})
export class ReceiptsSection implements OnInit {
  private readonly api = inject(FatturazioneService);
  private readonly downloads = inject(Downloads);

  protected readonly paths = {
    receipts: FatturazioneService.BillingReceiptsCsvPath,
    documents: FatturazioneService.BillingDocumentsCsvPath,
    xml: FatturazioneService.BillingXmlArchivePath,
  };
  protected readonly register = signal<ReceiptRegisterResponse | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected from: string;
  protected to: string;

  constructor() {
    const today = new Date();
    this.from = isoDay(new Date(today.getFullYear(), today.getMonth(), 1));
    this.to = isoDay(today);
  }

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.error.set(null);
    this.api.billingReceipts({ from: this.from, to: this.to }).subscribe({
      next: (register) => this.register.set(register),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(path: string): void {
    this.error.set(null);
    this.downloads
      .save(path, { from: this.from, to: this.to })
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }

  protected rate(vat: VatSummaryResponse): string {
    const nature = vat.nature && !vat.foreignVat ? ` (${vat.nature})` : '';
    return `IVA ${vat.rate}%${vat.foreignVat ? ' estera' : ''}${nature}`;
  }
}
