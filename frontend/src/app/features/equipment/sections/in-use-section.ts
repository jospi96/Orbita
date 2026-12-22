import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AssignedEquipmentResponse } from '@core/api/generated/models';
import { PersonaleDotazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { EQUIPMENT_KIND, RETURN_OUTCOME, ReturnOutcome } from '@shared/util/equipment-labels';
import { formatDate } from '@shared/util/format';

/** Chi ha che cosa, cosa va ritirato da chi lascia l'azienda e le ultime restituzioni. */
@Component({
  selector: 'app-in-use-section',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (dueBack().length) {
        <div class="card stack">
          <h2>Da ritirare o liberare</h2>
          <p class="muted">Di chi non lavora più per l’azienda o ha il contratto in scadenza.</p>
          <ul>
            @for (x of dueBack(); track x.id) {
              <li>
                <span>
                  {{ x.employeeName }}: {{ x.name }}
                  @if (x.serial) {
                    <span class="muted">{{ x.serial }}</span>
                  }
                  @if (x.leavesOn) {
                    <span class="badge badge--warning"
                      >Contratto fino al {{ date(x.leavesOn) }}</span
                    >
                  }
                </span>
                <button class="btn btn--small" type="button" (click)="open(x)">
                  {{ x.kind === 'LICENSE' ? 'Libera il posto' : 'Ritira' }}
                </button>
              </li>
            }
          </ul>
        </div>
      }
      <div class="card stack">
        <div class="row">
          <label class="field">
            Cerca persona, dotazione o numero di serie
            <input type="search" [ngModel]="query()" (ngModelChange)="query.set($event)" />
          </label>
          <label class="check">
            <input type="checkbox" [ngModel]="past()" (ngModelChange)="past.set($event)" />
            Mostra le restituzioni degli ultimi sei mesi
          </label>
        </div>
        <div class="scroll">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Persona</th>
                <th scope="col">Dotazione</th>
                <th scope="col">Numero di serie</th>
                <th scope="col">Dal</th>
                <th scope="col">Stato</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (x of rows(); track x.id) {
                <tr>
                  <td>{{ x.employeeName }}</td>
                  <td>
                    {{ x.name }}
                    <small class="muted"
                      >{{ kinds[x.kind] }}{{ x.note ? ', ' + x.note : '' }}</small
                    >
                  </td>
                  <td>{{ x.serial }}</td>
                  <td>{{ date(x.assignedOn) }}</td>
                  <td>
                    @if (x.outcome) {
                      {{ outcomes[x.outcome] }} il {{ date(x.returnedOn ?? '') }}
                      @if (x.returnNote) {
                        <small class="muted">{{ x.returnNote }}</small>
                      }
                    } @else if (x.confirmedOn) {
                      <span class="badge badge--success">Ricezione confermata</span>
                    } @else {
                      <span class="badge badge--warning">Da confermare</span>
                    }
                  </td>
                  <td class="actions">
                    @if (!x.returnedOn) {
                      <button class="btn btn--ghost btn--small" type="button" (click)="open(x)">
                        {{ x.kind === 'LICENSE' ? 'Libera il posto' : 'Ritira' }}
                      </button>
                    }
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="6" class="muted">Nessuna dotazione.</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </div>
    </div>
    @if (returning(); as x) {
      <app-modal [label]="x.name + ', ' + x.employeeName" (closed)="returning.set(null)">
        <form class="stack" (ngSubmit)="giveBack(x)">
          @if (x.kind === 'LICENSE') {
            <p>Il posto torna libero per un’altra persona.</p>
          } @else {
            <label class="field">
              Com’è andata
              <select name="outcome" [(ngModel)]="outcome">
                <option value="RETURNED">Restituito, torna disponibile</option>
                <option value="DAMAGED">Guasto, non torna in magazzino</option>
                <option value="LOST">Perso</option>
              </select>
            </label>
          }
          <label class="field">
            Nota
            <input name="note" maxlength="500" [(ngModel)]="note" />
          </label>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy()">Registra</button>
          </div>
        </form>
      </app-modal>
    }
  `,
  styles: `
    h2,
    .card p {
      margin: 0;
    }
    ul {
      margin: 0;
      padding: 0;
      list-style: none;
    }
    li {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      align-items: center;
      justify-content: space-between;
      padding: 0.375rem 0;
    }
    .row {
      align-items: flex-end;
    }
    .scroll {
      overflow-x: auto;
    }
    td small {
      display: block;
    }
  `,
})
export class InUseSection {
  private readonly api = inject(PersonaleDotazioniService);

  protected readonly kinds = EQUIPMENT_KIND;
  protected readonly outcomes = RETURN_OUTCOME;
  protected readonly date = formatDate;
  protected readonly equipment = signal<AssignedEquipmentResponse[]>([]);
  protected readonly query = signal('');
  protected readonly past = signal(false);
  protected readonly returning = signal<AssignedEquipmentResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected outcome: ReturnOutcome = 'RETURNED';
  protected note = '';

  protected readonly dueBack = computed(() => this.equipment().filter((x) => x.dueBack));
  protected readonly rows = computed(() => {
    const text = this.query().trim().toLowerCase();
    return this.equipment().filter(
      (x) =>
        (this.past() || !x.returnedOn) &&
        `${x.employeeName} ${x.name} ${x.serial ?? ''}`.toLowerCase().includes(text),
    );
  });

  constructor() {
    this.load();
  }

  protected open(piece: AssignedEquipmentResponse): void {
    this.outcome = 'RETURNED';
    this.note = '';
    this.returning.set(piece);
  }

  protected giveBack(piece: AssignedEquipmentResponse): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    const body = { outcome: this.outcome, note: this.note.trim() || undefined };
    this.api.equipmentGiveBack({ id: piece.id, body }).subscribe({
      next: () => {
        this.busy.set(false);
        this.returning.set(null);
        this.notice.set(`Registrato: ${piece.name}, ${piece.employeeName}.`);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.returning.set(null);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.equipmentOverview().subscribe({
      next: (overview) => this.equipment.set(overview.equipment),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
