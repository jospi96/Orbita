import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  linkedSignal,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ClientInvoiceResponse,
  InvoiceProposal,
  InvoiceProposalLine,
} from '@core/api/generated/models';
import { ConsulenzaFattureService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate, formatMoney, formatMonth, formatNumber } from '@shared/util/format';
import { HoursConfirmation } from './hours-confirmation';
import { invoiceTotals, suggestedKeys } from './invoice-totals';
import { quantityLabel } from './labels';

const HOLD_LABELS: Record<NonNullable<InvoiceProposalLine['hold']>, string> = {
  CONFIRMATION_NEEDED: 'Da far confermare',
  CONFIRMATION_PENDING: 'In attesa del cliente',
  HOURS_DISPUTED: 'Contestate dal cliente',
};

/** Proposta di fattura di un cliente: si scelgono le righe, si controlla il totale e si emette. */
@Component({
  selector: 'app-invoice-proposal-card',
  imports: [FormsModule, Alert, HoursConfirmation],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let p = proposal();
    <form class="card stack" #f="ngForm" (ngSubmit)="issue()">
      <div class="page-header">
        <h2>{{ p.clientName }}</h2>
        <span class="muted">{{ p.payment }}, scadenza {{ date(p.dueOn) }}</span>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (p.waitingHours > 0) {
        <p class="muted">
          Altre {{ number(p.waitingHours) }} ore aspettano ancora l’approvazione del responsabile.
        </p>
      }
      @for (c of p.confirmations; track c.projectId + c.month) {
        <app-hours-confirmation
          [confirmation]="c"
          [contacts]="p.contacts"
          (sent)="refresh.emit()"
        />
      }
      @if (p.lines.length) {
        <div class="scroll">
          <table class="table">
            <thead>
              <tr>
                <th scope="col"><span class="visually-hidden">In fattura</span></th>
                <th scope="col">Attività</th>
                <th scope="col">Mese</th>
                <th scope="col" class="num">Quantità</th>
                <th scope="col" class="num">Tariffa</th>
                <th scope="col" class="num">Importo</th>
              </tr>
            </thead>
            <tbody>
              @for (l of p.lines; track l.key) {
                <tr>
                  <td>
                    <input
                      type="checkbox"
                      [attr.aria-label]="'In fattura: ' + l.description"
                      [checked]="chosen().has(l.key)"
                      [disabled]="!!l.hold"
                      (change)="toggle(l.key)"
                    />
                  </td>
                  <td>
                    {{ l.description }}{{ l.employeeName ? ', ' + l.employeeName : '' }}
                    @if (l.hold; as hold) {
                      <span class="badge badge--warning">{{ holdLabels[hold] }}</span>
                    }
                    <small class="muted">
                      {{ l.project }}{{ l.purchaseOrder ? ', ordine ' + l.purchaseOrder : '' }}
                    </small>
                  </td>
                  <td>{{ l.month ? month(l.month) : 'Alla consegna' }}</td>
                  <td class="num">
                    {{ quantity(l) }}
                    @if (l.unit === 'DAY' && l.hours !== null) {
                      <small class="muted">{{ number(l.hours) }} ore</small>
                    }
                  </td>
                  <td class="num">{{ money(l.rate) }}</td>
                  <td class="num">{{ money(l.amount) }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (p.missing.length) {
          <app-alert tone="info">
            Per emettere la fattura completa nella scheda del cliente: {{ p.missing.join(', ') }}.
          </app-alert>
        }
        <div class="foot">
          <label class="field subject">
            Causale
            <input name="subject" required maxlength="200" [(ngModel)]="subject" />
          </label>
          @let t = totals();
          <dl class="totals">
            <dt>Imponibile</dt>
            <dd>{{ money(t.taxable) }}</dd>
            <dt>
              IVA {{ number(p.vat.rate) }}%{{ p.vat.nature ? ' (' + p.vat.nature + ')' : '' }}
            </dt>
            <dd>{{ money(t.vat) }}</dd>
            <dt><strong>Totale</strong></dt>
            <dd>
              <strong>{{ money(t.total) }}</strong>
            </dd>
          </dl>
        </div>
        <div class="row">
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="
              busy() || f.invalid || !configured() || !!p.missing.length || !chosen().size
            "
          >
            Emetti la fattura
          </button>
        </div>
      }
    </form>
  `,
  styles: `
    .page-header {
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
    .badge {
      margin-left: 0.4rem;
    }
    .foot {
      display: flex;
      flex-wrap: wrap;
      gap: 1rem 2rem;
      align-items: start;
      justify-content: space-between;
    }
    .subject {
      flex: 1 1 18rem;
      max-width: 32rem;
    }
    .totals {
      display: grid;
      grid-template-columns: auto auto;
      gap: 0.25rem 1.5rem;
      margin: 0;
    }
    .totals dd {
      margin: 0;
      text-align: right;
    }
  `,
})
export class InvoiceProposalCard {
  private readonly api = inject(ConsulenzaFattureService);

  readonly proposal = input.required<InvoiceProposal>();
  /** Primo giorno del mese della proposta. */
  readonly until = input.required<string>();
  /** Falso se mancano i dati fiscali dell'azienda. */
  readonly configured = input.required<boolean>();
  readonly issued = output<ClientInvoiceResponse>();
  readonly refresh = output<void>();

  protected readonly chosen = linkedSignal(() => suggestedKeys(this.proposal()));
  protected readonly subject = linkedSignal(() => `Prestazioni di ${formatMonth(this.until())}`);
  protected readonly totals = computed(() =>
    invoiceTotals(
      this.proposal().lines.filter((l) => this.chosen().has(l.key)),
      this.proposal().vat.rate,
    ),
  );
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly holdLabels = HOLD_LABELS;
  protected readonly money = formatMoney;
  protected readonly number = formatNumber;
  protected readonly date = formatDate;
  protected readonly month = formatMonth;
  protected readonly quantity = quantityLabel;

  protected toggle(key: string): void {
    this.chosen.update((keys) => {
      const next = new Set(keys);
      if (!next.delete(key)) {
        next.add(key);
      }
      return next;
    });
  }

  protected issue(): void {
    const { clientId, clientName } = this.proposal();
    const total = formatMoney(this.totals().total);
    if (!confirm(`Emettere a ${clientName} una fattura di ${total}? Il numero resta occupato.`)) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    const body = {
      clientId,
      month: this.until(),
      lines: [...this.chosen()],
      subject: this.subject().trim(),
    };
    this.api.consultingInvoiceIssue({ body }).subscribe({
      next: (invoice) => {
        this.busy.set(false);
        this.issued.emit(invoice);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
