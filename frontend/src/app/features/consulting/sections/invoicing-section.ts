import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ClientInvoiceResponse, InvoicingResponse } from '@core/api/generated/models';
import { ConsulenzaFattureService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { isoDay } from '@shared/util/format';
import { ClientInvoices } from './client-invoices';
import { InvoiceProposalCard } from './invoice-proposal-card';

/** Fino a metà mese di solito si fattura ancora il mese prima. */
const LAST_DAY_FOR_PREVIOUS_MONTH = 15;

/** `aaaa-mm` del mese da proporre in un giorno. */
export function monthToInvoice(today: Date): string {
  const back = today.getDate() <= LAST_DAY_FOR_PREVIOUS_MONTH ? 1 : 0;
  return isoDay(new Date(today.getFullYear(), today.getMonth() - back, 1)).slice(0, 7);
}

/** Fatture ai clienti: una proposta per cliente dal lavoro approvato, e quelle già emesse. */
@Component({
  selector: 'app-invoicing-section',
  imports: [RouterLink, Alert, ClientInvoices, InvoiceProposalCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <label class="field month">
        Lavoro fino a tutto il mese
        <input type="month" #m [value]="month()" (change)="choose(m.value)" />
      </label>
      @if (data(); as d) {
        @if (!d.configured) {
          <app-alert tone="info">
            Per emettere fatture servono i dati fiscali dell’azienda.
            @if (canConfigure) {
              <a routerLink="/ecommerce/fatturazione">Compilali in Fatturazione, Dati fiscali</a>.
            }
          </app-alert>
        }
        @for (p of d.proposals; track p.clientId) {
          <app-invoice-proposal-card
            [proposal]="p"
            [until]="month() + '-01'"
            [configured]="d.configured"
            (issued)="onIssued($event)"
            (refresh)="onAsked()"
          />
        } @empty {
          <div class="card muted">
            Niente da fatturare: qui arrivano le ore approvate, i canoni e le consegne.
          </div>
        }
      }
      <app-client-invoices [invoices]="invoices()" (credited)="onCredited($event)" />
    </div>
  `,
  styles: `
    .month {
      max-width: 16rem;
    }
  `,
})
export class InvoicingSection {
  private readonly api = inject(ConsulenzaFattureService);

  protected readonly canConfigure = inject(AuthSession).can('INVOICES_MANAGE');
  protected readonly month = signal(monthToInvoice(new Date()));
  protected readonly data = signal<InvoicingResponse | null>(null);
  protected readonly invoices = signal<ClientInvoiceResponse[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.loadProposals();
    this.api.consultingInvoiceInvoices().subscribe({
      next: (list) => this.invoices.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected choose(month: string): void {
    if (month) {
      this.month.set(month);
      this.notice.set(null);
      this.loadProposals();
    }
  }

  protected onIssued(invoice: ClientInvoiceResponse): void {
    this.invoices.update((list) => [invoice, ...list]);
    this.notice.set(`Fattura ${invoice.number} emessa a ${invoice.clientName}.`);
    this.loadProposals();
  }

  protected onCredited(invoice: ClientInvoiceResponse): void {
    this.invoices.update((list) => list.map((i) => (i.id === invoice.id ? invoice : i)));
    this.notice.set(`Fattura ${invoice.number} stornata con ${invoice.creditNumber}.`);
    this.loadProposals();
  }

  protected onAsked(): void {
    this.notice.set('Ore mandate al cliente.');
    this.loadProposals();
  }

  private loadProposals(): void {
    const month = this.month();
    this.error.set(null);
    this.api.consultingInvoiceProposals({ month: `${month}-01` }).subscribe({
      next: (data) => {
        // Se nel frattempo si è scelto un altro mese questa risposta è vecchia.
        if (month === this.month()) {
          this.data.set(data);
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
