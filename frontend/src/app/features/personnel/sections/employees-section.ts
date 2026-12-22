import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { EmployeeResponse, PayAlertResponse } from '@core/api/generated/models';
import { PersonaleService, PersonaleStipendiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate, formatMoney } from '@shared/util/format';
import { EmployeeEditor } from './employee-editor';
import { PaySheet } from './pay-sheet';

/** Elenco delle persone, con gli avvisi sui minimi per chi vede gli stipendi. */
@Component({
  selector: 'app-employees-section',
  imports: [FormsModule, Alert, EmployeeEditor, PaySheet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (alerts().length) {
        <div class="card stack">
          <h2>Paghe da adeguare</h2>
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Persona</th>
                <th scope="col">Livello</th>
                <th scope="col" class="num">Paga base</th>
                <th scope="col" class="num">Minimo</th>
                <th scope="col">Da quando</th>
              </tr>
            </thead>
            <tbody>
              @for (a of alerts(); track a.employeeId) {
                <tr>
                  <td>{{ a.employeeName }}</td>
                  <td>{{ a.agreementName }}, {{ a.level }}</td>
                  <td class="num">{{ money(a.basePay) }}</td>
                  <td class="num">{{ money(a.minimum) }}</td>
                  <td>
                    @if (a.upcoming) {
                      <span class="badge badge--warning">Dal {{ date(a.from) }}</span>
                    } @else {
                      <span class="badge badge--danger">Sotto dal {{ date(a.from) }}</span>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
      <div class="head">
        <div class="filters-row">
          <label class="field">
            Cerca
            <input
              type="search"
              placeholder="Nome, ruolo o competenza"
              [ngModel]="query()"
              (ngModelChange)="query.set($event)"
            />
          </label>
          <label class="check">
            <input type="checkbox" [ngModel]="inactive()" (ngModelChange)="inactive.set($event)" />
            Mostra anche chi non lavora più
          </label>
        </div>
        <button class="btn btn--primary" type="button" (click)="editing.set({ employee: null })">
          Nuova persona
        </button>
      </div>
      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Persona</th>
              <th scope="col">Rapporto</th>
              <th scope="col">Competenze</th>
              <th scope="col">Responsabile</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (e of visible(); track e.id) {
              <tr>
                <td>
                  <span class="name">{{ e.lastName }} {{ e.firstName }}</span>
                  @if (!e.active) {
                    <span class="badge">Non attivo</span>
                  }
                  <small class="muted">{{ e.jobTitle ?? '' }}</small>
                </td>
                <td>{{ e.kind === 'EXTERNAL' ? 'Esterno, partita IVA' : 'Dipendente' }}</td>
                <td>{{ e.skills ?? '' }}</td>
                <td>{{ names().get(e.managerId ?? '') ?? '' }}</td>
                <td class="actions">
                  @if (salaries()) {
                    <button class="btn btn--ghost btn--small" type="button" (click)="payOf.set(e)">
                      Contratto e costo
                    </button>
                  }
                  <button
                    class="btn btn--ghost btn--small"
                    type="button"
                    (click)="editing.set({ employee: e })"
                  >
                    Modifica
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">
                  {{ employees().length ? 'Nessuna persona trovata.' : 'Nessuna persona ancora.' }}
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (editing(); as target) {
      <app-employee-editor
        [employee]="target.employee"
        [employees]="employees()"
        (saved)="onSaved($event)"
        (closed)="editing.set(null)"
      />
    }
    @if (payOf(); as employee) {
      <app-pay-sheet [employee]="employee" (changed)="loadAlerts()" (closed)="payOf.set(null)" />
    }
  `,
  styles: `
    .head,
    .filters-row {
      display: flex;
      flex-wrap: wrap;
      gap: 1rem;
      align-items: end;
    }
    .head {
      justify-content: space-between;
    }
    .filters-row .field {
      min-width: 16rem;
    }
    .check {
      padding-bottom: 0.6rem;
    }
    .name {
      font-weight: 500;
      margin-right: 0.4rem;
    }
    td small {
      display: block;
    }
    .num {
      text-align: right;
    }
    .actions {
      text-align: right;
      white-space: nowrap;
    }
  `,
})
export class EmployeesSection implements OnInit {
  private readonly api = inject(PersonaleService);
  private readonly payApi = inject(PersonaleStipendiService);

  /** Vero se chi legge vede contratti e stipendi. */
  readonly salaries = input.required<boolean>();

  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected readonly employees = signal<EmployeeResponse[]>([]);
  protected readonly alerts = signal<PayAlertResponse[]>([]);
  protected readonly query = signal('');
  protected readonly inactive = signal(false);
  /** Persona aperta nella scheda; `employee` nullo per una nuova. */
  protected readonly editing = signal<{ employee: EmployeeResponse | null } | null>(null);
  protected readonly payOf = signal<EmployeeResponse | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly names = computed(
    () => new Map(this.employees().map((e) => [e.id, `${e.firstName} ${e.lastName}`])),
  );
  protected readonly visible = computed(() => {
    const words = this.query().toLowerCase().split(/\s+/).filter(Boolean);
    return this.employees().filter((e) => {
      const text = [e.firstName, e.lastName, e.jobTitle, e.skills].join(' ').toLowerCase();
      return (e.active || this.inactive()) && words.every((w) => text.includes(w));
    });
  });

  ngOnInit(): void {
    this.api.employeeList().subscribe({
      next: (list) => this.employees.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    this.loadAlerts();
  }

  protected loadAlerts(): void {
    if (!this.salaries()) {
      return;
    }
    this.payApi.payAlerts().subscribe({
      next: (list) => this.alerts.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected onSaved(saved: EmployeeResponse): void {
    this.editing.set(null);
    this.employees.update((list) =>
      [...list.filter((e) => e.id !== saved.id), saved].sort(
        (a, b) => a.lastName.localeCompare(b.lastName) || a.firstName.localeCompare(b.firstName),
      ),
    );
    this.loadAlerts();
  }
}
