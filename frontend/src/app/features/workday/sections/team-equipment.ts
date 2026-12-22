import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { EquipmentDecisionRequest, EquipmentRequestResponse } from '@core/api/generated/models';
import { PersonaleApprovazioneDelleDotazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { formatDate, formatMoney } from '@shared/util/format';
import { ReasonDialog } from './reason-dialog';

/** Richieste di hardware e licenze a cui rispondere. */
@Component({
  selector: 'app-team-equipment',
  imports: [FormsModule, Alert, Modal, ReasonDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Hardware e licenze da approvare</h2>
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
              <th scope="col">Richiesta</th>
              <th scope="col">Data</th>
              <th scope="col" class="num">Spesa prevista</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (x of requests(); track x.id) {
              <tr>
                <td>{{ x.employeeName }}</td>
                <td>
                  {{ x.name }}
                  @if (x.urgency === 'HIGH') {
                    <span class="badge badge--danger">Urgente</span>
                  }
                  <small class="muted">{{ x.motive }}</small>
                </td>
                <td>{{ date(x.askedOn) }}</td>
                <td class="num">
                  {{ x.estimatedCost === null ? 'Da indicare' : money(x.estimatedCost) }}
                </td>
                <td class="actions">
                  @if (x.approvedBy) {
                    <small class="muted">Sì di {{ x.approvedBy }}, sopra il limite di spesa</small>
                  }
                  @if (x.decidable) {
                    <button
                      class="btn btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="approve(x)"
                    >
                      Approva
                    </button>
                    <button
                      class="btn btn--small btn--danger"
                      type="button"
                      [disabled]="busy()"
                      (click)="rejecting.set(x)"
                    >
                      Rifiuta
                    </button>
                  } @else {
                    <span class="badge badge--warning">Aspetta l’amministratore</span>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">Nessuna richiesta in attesa.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (pricing(); as x) {
      <app-modal [label]="'Approva: ' + x.name" (closed)="pricing.set(null)">
        <form class="stack" #f="ngForm" (ngSubmit)="approvePriced(x)">
          <label class="field">
            Spesa prevista in euro
            <input name="cost" type="number" min="0" step="0.01" required [(ngModel)]="cost" />
            <small>Sopra il limite dell’azienda serve anche l’amministratore.</small>
          </label>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Approva
            </button>
          </div>
        </form>
      </app-modal>
    }
    @if (rejecting(); as x) {
      <app-reason-dialog
        [label]="'Rifiuta la richiesta di ' + x.employeeName"
        action="Rifiuta"
        (confirmed)="reject(x, $event)"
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
    }
    td small {
      display: block;
    }
    .actions .btn + .btn {
      margin-left: 0.5rem;
    }
  `,
})
export class TeamEquipment {
  private readonly api = inject(PersonaleApprovazioneDelleDotazioniService);

  protected readonly date = formatDate;
  protected readonly money = formatMoney;
  protected readonly requests = signal<EquipmentRequestResponse[]>([]);
  protected readonly pricing = signal<EquipmentRequestResponse | null>(null);
  protected readonly rejecting = signal<EquipmentRequestResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected cost: number | null = null;

  constructor() {
    this.load();
  }

  /** Le licenze si approvano anche senza conoscere la spesa: il limite non le riguarda. */
  protected approve(request: EquipmentRequestResponse): void {
    if (request.estimatedCost === null && request.kind !== 'LICENSE') {
      this.cost = null;
      this.pricing.set(request);
    } else {
      this.decide(request, { approved: true });
    }
  }

  protected approvePriced(request: EquipmentRequestResponse): void {
    this.pricing.set(null);
    this.decide(request, { approved: true, estimatedCost: this.cost ?? undefined });
  }

  protected reject(request: EquipmentRequestResponse, reason: string): void {
    this.rejecting.set(null);
    this.decide(request, { approved: false, reason: reason || undefined });
  }

  private decide(request: EquipmentRequestResponse, body: EquipmentDecisionRequest): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    this.api.teamEquipmentDecide({ id: request.id, body }).subscribe({
      next: (result) => {
        this.busy.set(false);
        this.notice.set(TeamEquipment.outcome(result));
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private static outcome(result: EquipmentRequestResponse): string {
    const what = `Richiesta di ${result.employeeName}`;
    if (result.status === 'ESCALATED') {
      return `${what} passata all’amministratore: supera il limite di spesa.`;
    }
    if (result.status === 'REJECTED') {
      return `${what} rifiutata.`;
    }
    return `${what} approvata. ${result.supplyNote ?? 'È pronta per la consegna'}.`;
  }

  private load(): void {
    this.api.teamEquipmentToDecide().subscribe({
      next: (list) => this.requests.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
