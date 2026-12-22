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
import { FormsModule } from '@angular/forms';
import { DocumentResponse, RecipientDto } from '@core/api/generated/models';
import { FatturazioneService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { DOCUMENT_TYPE_LABELS, SDI_STATUS_LABELS } from '@shared/util/billing-labels';
import { Downloads } from '@shared/util/download';
import { formatDate, formatDateTime, formatMoney, formatNumber } from '@shared/util/format';
import { Observable } from 'rxjs';
import { cleanRecipient, RecipientForm } from '@shared/components/recipient-form/recipient-form';

type Outcome = Exclude<DocumentResponse['sdiStatus'], 'READY' | 'SENT'>;

/** Un documento: contenuto, file da scaricare, invio allo SDI, esito e correzione del cliente. */
@Component({
  selector: 'app-document-detail',
  imports: [FormsModule, Alert, RecipientForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (data(); as d) {
      <div class="card stack">
        <div class="page-header">
          <h2>{{ typeLabels[d.type] }} {{ d.number }} · {{ statusLabels[d.sdiStatus] }}</h2>
          <button class="btn btn--ghost btn--small" type="button" (click)="closed.emit()">
            Chiudi
          </button>
        </div>
        <p>
          Del {{ date(d.issueDate) }}{{ d.orderNumber ? ', ordine ' + d.orderNumber : ''
          }}{{ d.relatedNumber ? ', riferita alla fattura ' + d.relatedNumber : ''
          }}{{ d.dueOn ? ', da pagare entro il ' + date(d.dueOn) : '' }}.
          @if (d.subject) {
            <br />{{ d.subject }}
          }
        </p>
        <p>
          <strong>{{ d.recipient.name }}</strong><br />
          {{ d.recipient.address.line }}, {{ d.recipient.address.postalCode }}
          {{ d.recipient.address.city }} {{ d.recipient.address.province }} ·
          {{ d.recipient.address.country }}
          @if (d.recipient.vatId) {
            <br />Partita IVA {{ d.recipient.vatId }}
          }
          @if (d.recipient.taxCode) {
            <br />Codice fiscale {{ d.recipient.taxCode }}
          }
        </p>
        <table class="table">
          <thead>
            <tr>
              <th>Descrizione</th>
              <th>Quantità</th>
              <th>IVA</th>
              <th>Senza IVA</th>
            </tr>
          </thead>
          <tbody>
            @for (l of d.lines; track $index) {
              <tr>
                <td>{{ l.description }}</td>
                <td>{{ number(l.quantity) }} {{ l.unit ?? '' }}</td>
                <td>{{ l.rate }}%</td>
                <td>{{ money(l.total, 'EUR') }}</td>
              </tr>
            }
            @for (v of d.vatSummary; track $index) {
              <tr>
                <td colspan="3">
                  IVA {{ v.rate }}% su {{ money(v.taxable, 'EUR') }}
                  <span class="muted"
                    >{{ v.foreignVat ? '(' + d.recipient.address.country + ', OSS)' : ''
                    }}{{ v.nature && !v.foreignVat ? v.nature + ' ' + (v.note ?? '') : '' }}</span
                  >
                </td>
                <td>{{ money(v.vat, 'EUR') }}</td>
              </tr>
            }
            <tr>
              <td colspan="3"><strong>Totale</strong></td>
              <td>
                <strong>{{ money(d.total, 'EUR') }}</strong>
              </td>
            </tr>
            @if (d.stampDuty > 0) {
              <tr>
                <td colspan="3">Bollo a carico dell'azienda</td>
                <td>{{ money(d.stampDuty, 'EUR') }}</td>
              </tr>
            }
          </tbody>
        </table>
        @if (d.sdiMessage) {
          <p class="warn">{{ d.sdiMessage }}</p>
        }
        @if (d.sentAt) {
          <p class="muted">
            Inviata il {{ dateTime(d.sentAt) }}{{ d.sdiProvider ? ' con ' + d.sdiProvider : ''
            }}{{ d.outcomeAt ? ', esito del ' + dateTime(d.outcomeAt) : '' }}.
          </p>
        }
        <div class="actions">
          <button class="btn btn--ghost" type="button" (click)="download('pdf')">PDF</button>
          <button class="btn btn--ghost" type="button" (click)="download('xml')">File XML</button>
          @if (canManage()) {
            @if (d.sdiStatus === 'READY' && canSend()) {
              <button class="btn btn--primary" type="button" [disabled]="busy()" (click)="send()">
                Invia allo SDI
              </button>
            }
            @if (d.correctable) {
              <button class="btn btn--ghost" type="button" (click)="startCorrection(d)">
                Correggi il cliente
              </button>
            }
            @if (d.sdiStatus !== 'DELIVERED') {
              <button class="btn btn--ghost" type="button" (click)="outcomeOpen.set(true)">
                Scrivi l'esito a mano
              </button>
            }
          }
        </div>

        @if (outcomeOpen()) {
          <form class="stack" (ngSubmit)="recordOutcome()">
            <h3>Esito dello SDI</h3>
            <p class="muted">Per le fatture caricate a mano sul portale.</p>
            <div class="row">
              <label class="field"
                >Esito
                <select name="outcome" [(ngModel)]="outcome">
                  <option value="DELIVERED">Consegnata</option>
                  <option value="UNDELIVERED">Non recapitata</option>
                  <option value="REJECTED">Scartata</option>
                </select>
              </label>
              <label class="field"
                >Motivo, se scartata
                <input name="outcomeMessage" maxlength="1000" [(ngModel)]="outcomeMessage"
              /></label>
            </div>
            <div class="actions">
              <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
              <button class="btn btn--ghost" type="button" (click)="outcomeOpen.set(false)">
                Annulla
              </button>
            </div>
          </form>
        }
        @if (correction(); as r) {
          <form class="stack" (ngSubmit)="correct(r)">
            <h3>Dati del cliente</h3>
            <p class="muted">Il documento tiene numero e data; si prepara un nuovo file.</p>
            <app-recipient-form [value]="r" />
            <div class="actions">
              <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
              <button class="btn btn--ghost" type="button" (click)="correction.set(null)">
                Annulla
              </button>
            </div>
          </form>
        }
      </div>
    }
  `,
})
export class DocumentDetail {
  private readonly api = inject(FatturazioneService);
  private readonly downloads = inject(Downloads);

  readonly documentId = input.required<string>();
  readonly canManage = input(false);
  /** C'è un intermediario attivo. */
  readonly canSend = input(false);
  readonly changed = output<void>();
  readonly closed = output<void>();

  protected readonly data = signal<DocumentResponse | null>(null);
  protected readonly correction = signal<RecipientDto | null>(null);
  protected readonly outcomeOpen = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly typeLabels = DOCUMENT_TYPE_LABELS;
  protected readonly statusLabels = SDI_STATUS_LABELS;
  protected readonly money = formatMoney;
  protected readonly number = formatNumber;
  protected readonly date = formatDate;
  protected readonly dateTime = formatDateTime;
  protected outcome: Outcome = 'DELIVERED';
  protected outcomeMessage = '';

  constructor() {
    effect(() => {
      const id = this.documentId();
      untracked(() => {
        this.show(null);
        this.api.billingDocument({ id }).subscribe({
          next: (document) => this.show(document),
          error: (e: unknown) => this.fail(e),
        });
      });
    });
  }

  protected download(kind: 'pdf' | 'xml'): void {
    const path =
      kind === 'pdf' ? FatturazioneService.BillingPdfPath : FatturazioneService.BillingXmlPath;
    this.downloads
      .save(path.replace('{id}', this.documentId()))
      .subscribe({ error: (e: unknown) => this.fail(e) });
  }

  protected send(): void {
    this.apply(this.api.billingSend({ id: this.documentId() }));
  }

  protected startCorrection(document: DocumentResponse): void {
    this.correction.set({
      ...document.recipient,
      address: { ...document.recipient.address },
    });
  }

  protected correct(recipient: RecipientDto): void {
    this.apply(this.api.billingCorrect({ id: this.documentId(), body: cleanRecipient(recipient) }));
  }

  protected recordOutcome(): void {
    this.apply(
      this.api.billingOutcome({
        id: this.documentId(),
        body: { status: this.outcome, message: this.outcomeMessage || undefined },
      }),
    );
  }

  private apply(request: Observable<DocumentResponse>): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (document) => {
        this.show(document);
        this.changed.emit();
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private show(document: DocumentResponse | null): void {
    this.busy.set(false);
    this.error.set(null);
    this.correction.set(null);
    this.outcomeOpen.set(false);
    this.data.set(document);
  }

  private fail(e: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(e));
  }
}
