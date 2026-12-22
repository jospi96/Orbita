import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { EquipmentRequestResponse } from '@core/api/generated/models';
import { PersonaleDotazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { EQUIPMENT_KIND } from '@shared/util/equipment-labels';
import { formatDate } from '@shared/util/format';
import { HandoverForm } from './handover-form';

/** Richieste approvate da consegnare, e consegne senza richiesta. */
@Component({
  selector: 'app-deliveries-section',
  imports: [FormsModule, Alert, Modal, HandoverForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="row">
        <button class="btn" type="button" (click)="direct.set(true)">
          Consegna senza richiesta
        </button>
      </div>
      <div class="card scroll">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Persona</th>
              <th scope="col">Richiesta</th>
              <th scope="col">Tipo</th>
              <th scope="col">Chiesta il</th>
              <th scope="col">Situazione</th>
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
                <td>{{ kinds[x.kind] }}</td>
                <td>{{ date(x.askedOn) }}</td>
                <td>
                  @if (x.ready) {
                    <span class="badge badge--success">
                      {{ x.kind === 'LICENSE' ? 'Posto disponibile' : 'Messo da parte' }}
                    </span>
                  } @else {
                    <span class="badge badge--warning">Da procurare</span>
                  }
                  @if (x.supplyNote) {
                    <small class="muted">{{ x.supplyNote }}</small>
                  }
                </td>
                <td class="actions">
                  <button class="btn btn--small" type="button" (click)="delivering.set(x)">
                    Consegna
                  </button>
                  <button class="btn btn--ghost btn--small" type="button" (click)="ask(x)">
                    Annulla
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="6" class="muted">Niente da consegnare.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (delivering(); as x) {
      <app-modal [label]="'Consegna a ' + x.employeeName" (closed)="delivering.set(null)">
        <app-handover-form [request]="x" (delivered)="done($event)" />
      </app-modal>
    }
    @if (direct()) {
      <app-modal label="Consegna senza richiesta" (closed)="direct.set(false)">
        <app-handover-form (delivered)="done($event)" />
      </app-modal>
    }
    @if (cancelling(); as x) {
      <app-modal [label]="'Annulla la richiesta di ' + x.employeeName" (closed)="closeCancel()">
        <form class="stack" (ngSubmit)="cancel(x)">
          <label class="field">
            Motivo, lo legge chi ha fatto la richiesta
            <input name="reason" maxlength="500" [(ngModel)]="reason" />
          </label>
          <div class="row">
            <button class="btn btn--danger" type="submit" [disabled]="busy()">
              Annulla la richiesta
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
    td small {
      display: block;
    }
    .actions {
      white-space: nowrap;
    }
  `,
})
export class DeliveriesSection {
  private readonly api = inject(PersonaleDotazioniService);

  protected readonly kinds = EQUIPMENT_KIND;
  protected readonly date = formatDate;
  protected readonly requests = signal<EquipmentRequestResponse[]>([]);
  protected readonly delivering = signal<EquipmentRequestResponse | null>(null);
  protected readonly cancelling = signal<EquipmentRequestResponse | null>(null);
  protected readonly direct = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected reason = '';

  constructor() {
    this.load();
  }

  protected done(message: string): void {
    this.delivering.set(null);
    this.direct.set(false);
    this.error.set(null);
    this.notice.set(message);
    this.load();
  }

  protected ask(request: EquipmentRequestResponse): void {
    this.reason = '';
    this.cancelling.set(request);
  }

  protected closeCancel(): void {
    this.cancelling.set(null);
  }

  protected cancel(request: EquipmentRequestResponse): void {
    this.busy.set(true);
    const body = { reason: this.reason.trim() || undefined };
    this.api.equipmentCancel({ id: request.id, body }).subscribe({
      next: () => {
        this.busy.set(false);
        this.cancelling.set(null);
        this.done(`Richiesta di ${request.employeeName} annullata.`);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.cancelling.set(null);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.equipmentOverview().subscribe({
      next: (overview) => this.requests.set(overview.toDeliver),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
