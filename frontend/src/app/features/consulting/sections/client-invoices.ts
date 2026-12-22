import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ClientInvoiceResponse } from '@core/api/generated/models';
import { ConsulenzaFattureService, FatturazioneService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { SDI_STATUS_LABELS } from '@shared/util/billing-labels';
import { Downloads } from '@shared/util/download';
import { formatDate, formatMoney } from '@shared/util/format';

/** Fatture emesse ai clienti, con i file da scaricare e lo storno. */
@Component({
  selector: 'app-client-invoices',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Fatture emesse</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="scroll">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Numero</th>
              <th scope="col">Cliente</th>
              <th scope="col">Data</th>
              <th scope="col">Scadenza</th>
              <th scope="col" class="num">Totale</th>
              <th scope="col">Stato</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (i of invoices(); track i.id) {
              <tr>
                <td>{{ i.number }}</td>
                <td>{{ i.clientName }}</td>
                <td>{{ date(i.issuedOn) }}</td>
                <td>{{ date(i.dueOn) }}</td>
                <td class="num">{{ money(i.total) }}</td>
                <td>
                  @if (i.creditNumber) {
                    <span class="badge">Stornata con {{ i.creditNumber }}</span>
                  } @else if (i.sdiStatus) {
                    {{ statusLabels[i.sdiStatus] }}
                  }
                  @if (i.sdiMessage) {
                    <small class="muted">{{ i.sdiMessage }}</small>
                  }
                </td>
                <td class="actions">
                  <button
                    class="btn btn--ghost btn--small"
                    type="button"
                    (click)="download(i.documentId, 'pdf')"
                  >
                    PDF
                  </button>
                  <button
                    class="btn btn--ghost btn--small"
                    type="button"
                    (click)="download(i.documentId, 'xml')"
                  >
                    XML
                  </button>
                  @if (!i.creditNumber) {
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="crediting.set(i)"
                    >
                      Storna
                    </button>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="7" class="muted">Nessuna fattura ancora.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (crediting(); as target) {
      <app-modal [label]="'Storna la fattura ' + target.number" (closed)="crediting.set(null)">
        <form class="stack" #f="ngForm" (ngSubmit)="credit(target)">
          <p>
            Si emette una nota di credito per l’intero importo e il lavoro torna da fatturare. Non
            si può annullare.
          </p>
          <label class="field">
            Motivo, scritto nella nota di credito
            <input name="reason" required maxlength="200" [(ngModel)]="reason" />
          </label>
          <div class="row">
            <button class="btn btn--danger" type="submit" [disabled]="busy() || f.invalid">
              Emetti la nota di credito
            </button>
          </div>
        </form>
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
    .actions {
      white-space: nowrap;
    }
    td small {
      display: block;
    }
  `,
})
export class ClientInvoices {
  private readonly api = inject(ConsulenzaFattureService);
  private readonly downloads = inject(Downloads);

  readonly invoices = input.required<readonly ClientInvoiceResponse[]>();
  readonly credited = output<ClientInvoiceResponse>();

  protected readonly crediting = signal<ClientInvoiceResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly statusLabels = SDI_STATUS_LABELS;
  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected reason = '';

  protected download(documentId: string, kind: 'pdf' | 'xml'): void {
    const path =
      kind === 'pdf' ? FatturazioneService.BillingPdfPath : FatturazioneService.BillingXmlPath;
    this.downloads
      .save(path.replace('{id}', documentId))
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }

  protected credit(invoice: ClientInvoiceResponse): void {
    this.busy.set(true);
    this.error.set(null);
    this.api
      .consultingInvoiceCredit({ id: invoice.id, body: { reason: this.reason.trim() } })
      .subscribe({
        next: (updated) => {
          this.busy.set(false);
          this.crediting.set(null);
          this.reason = '';
          this.credited.emit(updated);
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.crediting.set(null);
          this.error.set(problemMessage(e));
        },
      });
  }
}
