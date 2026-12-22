import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AbsenceRequest, AbsenceResponse, EmployeeResponse } from '@core/api/generated/models';
import { PersonaleApprovazioniService, PersonaleService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { isoDay } from '@shared/util/format';
import { Observable } from 'rxjs';
import { balanceLabel, formatHours, leaveLabel, leavePeriod } from './labels';
import { LeaveForm } from './leave-form';
import { ReasonDialog } from './reason-dialog';

/** Assenze del gruppo: quelle a cui rispondere e chi manca nei prossimi giorni. */
@Component({
  selector: 'app-team-leave',
  imports: [FormsModule, Alert, Modal, LeaveForm, ReasonDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error() && !registering()) {
        <app-alert>{{ error() }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="card stack">
        <h2>Ferie e permessi da approvare</h2>
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Persona</th>
              <th scope="col">Periodo</th>
              <th scope="col">Motivo</th>
              <th scope="col" class="num">Ore</th>
              <th scope="col">Saldo</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (x of pending(); track x.id) {
              <tr>
                <td>{{ x.employeeName }}</td>
                <td>{{ period(x) }}</td>
                <td>
                  {{ label(x.type) }}
                  @if (x.note) {
                    <small class="muted">{{ x.note }}</small>
                  }
                  @if (together(x); as names) {
                    <small class="muted">Negli stessi giorni: {{ names }}</small>
                  }
                </td>
                <td class="num">{{ number(x.totalHours) }}</td>
                <td>
                  @if (x.balance; as b) {
                    {{ balance(b) }}
                    @if (b.yearEnd < 0) {
                      <span class="badge badge--danger">Supera il saldo</span>
                    }
                  }
                </td>
                <td class="actions">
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
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="6" class="muted">Nessuna richiesta in attesa.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <div class="card stack">
        <div class="head">
          <h2>Assenze approvate</h2>
          <div class="row">
            <label class="check">
              <input type="checkbox" [ngModel]="past()" (ngModelChange)="past.set($event)" />
              Mostra anche le ultime concluse
            </label>
            @if (canRegister) {
              <button class="btn" type="button" (click)="openRegister()">
                Registra un’assenza
              </button>
            }
          </div>
        </div>
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Persona</th>
              <th scope="col">Periodo</th>
              <th scope="col">Motivo</th>
              <th scope="col" class="num">Ore</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (x of approved(); track x.id) {
              <tr>
                <td>{{ x.employeeName }}</td>
                <td>{{ period(x) }}</td>
                <td>
                  {{ label(x.type) }}
                  @if (x.certificate) {
                    <small class="muted">Protocollo {{ x.certificate }}</small>
                  }
                </td>
                <td class="num">{{ number(x.totalHours) }}</td>
                <td class="actions">
                  <button
                    class="btn btn--ghost btn--small"
                    type="button"
                    [disabled]="busy()"
                    (click)="cancel(x)"
                  >
                    Annulla
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">Nessuna assenza in corso o in arrivo.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (rejecting(); as x) {
      <app-reason-dialog
        [label]="'Rifiuta la richiesta di ' + x.employeeName"
        action="Rifiuta"
        (confirmed)="reject(x, $event)"
        (closed)="rejecting.set(null)"
      />
    }
    @if (registering()) {
      <app-modal label="Registra un’assenza" (closed)="registering.set(false)">
        <div class="stack">
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          <p class="muted">Risulta subito approvata.</p>
          <label class="field">
            Persona
            <select [ngModel]="personId()" (ngModelChange)="personId.set($event)">
              <option value="" disabled>Scegli</option>
              @for (p of people(); track p.id) {
                <option [value]="p.id">{{ p.lastName }} {{ p.firstName }}</option>
              }
            </select>
          </label>
          <app-leave-form
            action="Registra"
            [busy]="busy() || !personId()"
            (sent)="register($event)"
          />
        </div>
      </app-modal>
    }
  `,
  styles: `
    .head {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      align-items: center;
      justify-content: space-between;
    }
    h2 {
      margin: 0;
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
export class TeamLeave {
  private readonly api = inject(PersonaleApprovazioniService);
  private readonly employees = inject(PersonaleService);

  /** L'elenco di tutte le persone lo legge solo chi gestisce il personale. */
  protected readonly canRegister = inject(AuthSession).can('PERSONNEL_MANAGE');
  protected readonly number = formatHours;
  protected readonly label = leaveLabel;
  protected readonly period = leavePeriod;
  protected readonly balance = balanceLabel;
  protected readonly absences = signal<AbsenceResponse[]>([]);
  protected readonly past = signal(false);
  protected readonly rejecting = signal<AbsenceResponse | null>(null);
  protected readonly registering = signal(false);
  protected readonly people = signal<EmployeeResponse[]>([]);
  protected readonly personId = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected readonly pending = computed(() =>
    this.absences().filter((x) => x.status === 'PENDING'),
  );
  protected readonly approved = computed(() => {
    const today = isoDay(new Date());
    return this.absences().filter(
      (x) => x.status === 'APPROVED' && (this.past() || x.endsOn >= today),
    );
  });

  constructor() {
    this.load();
  }

  /** Altri del gruppo già assenti in quei giorni. */
  protected together(request: AbsenceResponse): string {
    const names = this.absences()
      .filter(
        (x) =>
          x.status === 'APPROVED' &&
          x.employeeId !== request.employeeId &&
          x.startsOn <= request.endsOn &&
          x.endsOn >= request.startsOn,
      )
      .map((x) => x.employeeName);
    return [...new Set(names)].join(', ');
  }

  protected approve(absence: AbsenceResponse): void {
    this.run(
      this.api.teamAbsenceDecide({ id: absence.id, body: { approved: true } }),
      `Assenza di ${absence.employeeName} approvata.`,
    );
  }

  protected reject(absence: AbsenceResponse, reason: string): void {
    this.rejecting.set(null);
    this.run(
      this.api.teamAbsenceDecide({
        id: absence.id,
        body: { approved: false, reason: reason || undefined },
      }),
      `Richiesta di ${absence.employeeName} rifiutata.`,
    );
  }

  protected cancel(absence: AbsenceResponse): void {
    if (confirm(`Annullare l’assenza di ${absence.employeeName}, ${leavePeriod(absence)}?`)) {
      this.run(
        this.api.teamAbsenceCancel({ id: absence.id }),
        `Assenza di ${absence.employeeName} annullata.`,
      );
    }
  }

  protected openRegister(): void {
    this.error.set(null);
    this.personId.set('');
    this.registering.set(true);
    this.employees.employeeList().subscribe({
      next: (list) => this.people.set(list.filter((p) => p.active)),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected register(body: AbsenceRequest): void {
    this.run(
      this.api.teamAbsenceRegister({ employeeId: this.personId(), body }),
      'Assenza registrata.',
    );
  }

  private run(request: Observable<AbsenceResponse>, message: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.registering.set(false);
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
    this.api.teamAbsenceTeam().subscribe({
      next: (list) => this.absences.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
