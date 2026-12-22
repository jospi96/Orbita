import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import {
  AssignedEquipmentResponse,
  EquipmentOption,
  EquipmentRequestResponse,
  MyEquipment as MyEquipmentData,
  NewEquipmentRequest,
} from '@core/api/generated/models';
import { PersonaleLeMieDotazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { EQUIPMENT_REQUEST_STATUS } from '@shared/util/equipment-labels';
import { formatDate } from '@shared/util/format';
import { Observable } from 'rxjs';
import { EquipmentRequestForm } from './equipment-request-form';

/** Hardware e licenze di chi ha fatto l'accesso, con le sue richieste. */
@Component({
  selector: 'app-my-equipment',
  imports: [Alert, Modal, EquipmentRequestForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error() && !asking()) {
        <app-alert>{{ error() }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (data(); as d) {
        <div class="row">
          <button class="btn btn--primary" type="button" (click)="open()">Nuova richiesta</button>
        </div>
        <div class="card stack">
          <h2>Cosa ho in uso</h2>
          <div class="scroll">
            <table class="table">
              <thead>
                <tr>
                  <th scope="col">Dotazione</th>
                  <th scope="col">Numero di serie</th>
                  <th scope="col">Dal</th>
                  <th scope="col">Scadenza</th>
                  <th scope="col">Ricezione</th>
                </tr>
              </thead>
              <tbody>
                @for (x of d.equipment; track x.id) {
                  <tr>
                    <td>
                      {{ x.name }}
                      @if (x.note) {
                        <small class="muted">{{ x.note }}</small>
                      }
                    </td>
                    <td>{{ x.serial }}</td>
                    <td>{{ date(x.assignedOn) }}</td>
                    <td>{{ x.renewsOn ? date(x.renewsOn) : '' }}</td>
                    <td>
                      @if (x.confirmedOn) {
                        Confermata il {{ date(x.confirmedOn) }}
                      } @else {
                        <button
                          class="btn btn--small"
                          type="button"
                          [disabled]="busy()"
                          (click)="confirm(x)"
                        >
                          Conferma di averla ricevuta
                        </button>
                      }
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="5" class="muted">Non hai ancora niente in uso.</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
        <div class="card stack">
          <h2>Le mie richieste</h2>
          <div class="scroll">
            <table class="table">
              <thead>
                <tr>
                  <th scope="col">Richiesta</th>
                  <th scope="col">Data</th>
                  <th scope="col">Stato</th>
                  <th scope="col"><span class="visually-hidden">Azioni</span></th>
                </tr>
              </thead>
              <tbody>
                @for (x of d.requests; track x.id) {
                  <tr>
                    <td>
                      {{ x.name }}
                      <small class="muted">{{ x.motive }}</small>
                    </td>
                    <td>{{ date(x.askedOn) }}</td>
                    <td>
                      <span [class]="statuses[x.status].badge">{{ statuses[x.status].label }}</span>
                      @if (x.reason) {
                        <small class="muted">{{ x.reason }}</small>
                      }
                    </td>
                    <td class="actions">
                      @if (withdrawable(x)) {
                        <button
                          class="btn btn--ghost btn--small"
                          type="button"
                          [disabled]="busy()"
                          (click)="withdraw(x)"
                        >
                          Ritira
                        </button>
                      }
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="4" class="muted">Nessuna richiesta ancora.</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      }
    </div>
    @if (asking()) {
      <app-modal label="Nuova richiesta" (closed)="asking.set(false)">
        <div class="stack">
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          <app-equipment-request-form
            [options]="options()"
            [busy]="busy()"
            (sent)="request($event)"
          />
        </div>
      </app-modal>
    }
  `,
  styles: `
    h2 {
      margin: 0;
    }
    .scroll {
      overflow-x: auto;
    }
    td small {
      display: block;
    }
  `,
})
export class MyEquipment {
  private readonly api = inject(PersonaleLeMieDotazioniService);

  protected readonly statuses = EQUIPMENT_REQUEST_STATUS;
  protected readonly date = formatDate;
  protected readonly data = signal<MyEquipmentData | null>(null);
  protected readonly options = signal<EquipmentOption[]>([]);
  protected readonly asking = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected open(): void {
    this.error.set(null);
    this.notice.set(null);
    this.asking.set(true);
    this.api.myEquipmentOptions().subscribe({
      next: (options) => this.options.set(options),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected withdrawable(request: EquipmentRequestResponse): boolean {
    return ['PENDING', 'ESCALATED', 'APPROVED'].includes(request.status);
  }

  protected request(body: NewEquipmentRequest): void {
    this.run(this.api.myEquipmentRequest({ body }), 'Richiesta mandata al responsabile.');
  }

  protected withdraw(request: EquipmentRequestResponse): void {
    if (window.confirm(`Ritirare la richiesta di ${request.name}?`)) {
      this.run(this.api.myEquipmentWithdraw({ id: request.id }), 'Richiesta ritirata.');
    }
  }

  protected confirm(piece: AssignedEquipmentResponse): void {
    this.run(this.api.myEquipmentConfirm({ id: piece.id }), `Ricezione confermata: ${piece.name}.`);
  }

  private run(request: Observable<unknown>, message: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.asking.set(false);
        this.notice.set(message);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.myEquipmentMine().subscribe({
      next: (data) => this.data.set(data),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
