import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LeaveAccountResponse } from '@core/api/generated/models';
import { PersonaleFerieECalendarioService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { WorkCalendarForm } from './work-calendar-form';

/** Saldi di ferie e permessi delle persone, e calendario dell'azienda. */
@Component({
  selector: 'app-leave-accounts-section',
  imports: [FormsModule, Alert, Modal, WorkCalendarForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error() && !editing()) {
        <app-alert>{{ error() }}</app-alert>
      }
      <div class="card stack">
        <h2>Saldi in ore</h2>
        <p class="muted">
          Ogni mese concluso matura un dodicesimo delle ore annue del contratto. Se una persona
          lavorava già prima di usare Orbita, scrivi il saldo da cui partire.
        </p>
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Persona</th>
              <th scope="col" class="num">Ferie</th>
              <th scope="col" class="num">A fine anno</th>
              <th scope="col" class="num">Permessi</th>
              <th scope="col" class="num">A fine anno</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (a of accounts(); track a.employeeId) {
              <tr>
                <td>{{ a.employeeName }}</td>
                @if (a.vacation || a.permit) {
                  <td class="num">{{ hours(a.vacation?.available) }}</td>
                  <td class="num">{{ hours(a.vacation?.yearEnd) }}</td>
                  <td class="num">{{ hours(a.permit?.available) }}</td>
                  <td class="num">{{ hours(a.permit?.yearEnd) }}</td>
                } @else {
                  <td colspan="4" class="muted">Nessun saldo: non ha un contratto nazionale.</td>
                }
                <td class="actions">
                  <button class="btn btn--ghost btn--small" type="button" (click)="edit(a)">
                    Correggi
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="6" class="muted">Nessuna persona ancora.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-work-calendar-form />
    </div>
    @if (editing(); as v) {
      <app-modal [label]="'Saldo di ' + v.employeeName" (closed)="editing.set(null)">
        <form class="stack" #f="ngForm" (ngSubmit)="save(v)">
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          <label class="field">
            Si matura dal mese di
            <input name="countedFrom" type="date" required [(ngModel)]="v.countedFrom" />
            <small>Vale dal primo giorno di quel mese. Le assenze precedenti non si contano.</small>
          </label>
          <div class="grid-2">
            <label class="field">
              Ferie già disponibili, in ore
              <input
                name="vacationOpening"
                type="number"
                step="0.01"
                required
                [(ngModel)]="v.vacationOpening"
              />
            </label>
            <label class="field">
              Permessi già disponibili, in ore
              <input
                name="permitOpening"
                type="number"
                step="0.01"
                required
                [(ngModel)]="v.permitOpening"
              />
            </label>
            <label class="field">
              Ore di ferie all’anno
              <input
                name="vacationYear"
                type="number"
                min="0"
                step="0.01"
                placeholder="Come da contratto"
                [(ngModel)]="v.vacationYear"
              />
            </label>
            <label class="field">
              Ore di permesso all’anno
              <input
                name="permitYear"
                type="number"
                min="0"
                step="0.01"
                placeholder="Come da contratto"
                [(ngModel)]="v.permitYear"
              />
            </label>
          </div>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Salva
            </button>
          </div>
        </form>
      </app-modal>
    }
  `,
  styles: `
    h2 {
      margin: 0;
    }
    .num {
      text-align: right;
    }
  `,
})
export class LeaveAccountsSection {
  private readonly api = inject(PersonaleFerieECalendarioService);

  protected readonly accounts = signal<LeaveAccountResponse[]>([]);
  protected readonly editing = signal<LeaveAccountResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected hours(value: number | undefined): string {
    return value === undefined
      ? ''
      : new Intl.NumberFormat('it', { maximumFractionDigits: 2 }).format(value);
  }

  protected edit(account: LeaveAccountResponse): void {
    this.error.set(null);
    this.editing.set({ ...account });
  }

  protected save(v: LeaveAccountResponse): void {
    this.busy.set(true);
    this.error.set(null);
    this.api
      .leaveAccountUpdateAccount({
        employeeId: v.employeeId,
        body: {
          countedFrom: v.countedFrom,
          vacationOpening: v.vacationOpening,
          permitOpening: v.permitOpening,
          vacationYear: v.vacationYear ?? undefined,
          permitYear: v.permitYear ?? undefined,
        },
      })
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.editing.set(null);
          this.load();
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }

  private load(): void {
    this.api.leaveAccountAccounts().subscribe({
      next: (list) => this.accounts.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
