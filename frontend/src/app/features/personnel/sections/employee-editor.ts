import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AccountOption, EmployeeRequest, EmployeeResponse } from '@core/api/generated/models';
import { PersonaleService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';

/** Scheda di una persona nuova o esistente, senza dati economici. */
@Component({
  selector: 'app-employee-editor',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal
      [label]="employee() ? 'Modifica ' + draft.firstName + ' ' + draft.lastName : 'Nuova persona'"
      (closed)="closed.emit()"
    >
      <form class="stack" (ngSubmit)="save()" #f="ngForm">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        <div class="grid-2">
          <label class="field">
            Nome
            <input name="firstName" required maxlength="100" [(ngModel)]="draft.firstName" />
          </label>
          <label class="field">
            Cognome
            <input name="lastName" required maxlength="100" [(ngModel)]="draft.lastName" />
          </label>
          <label class="field">
            Rapporto
            <select name="kind" [(ngModel)]="draft.kind">
              <option value="EMPLOYEE">Dipendente</option>
              <option value="EXTERNAL">Esterno con partita IVA</option>
            </select>
          </label>
          <label class="field">
            Ruolo
            <input name="jobTitle" maxlength="150" [(ngModel)]="draft.jobTitle" />
          </label>
          <label class="field">
            Email
            <input name="email" type="email" email maxlength="254" [(ngModel)]="draft.email" />
          </label>
          <label class="field">
            Telefono
            <input name="phone" type="tel" maxlength="30" [(ngModel)]="draft.phone" />
          </label>
          <label class="field">
            Codice fiscale
            <input name="taxCode" maxlength="16" [(ngModel)]="draft.taxCode" />
          </label>
          @if (draft.kind === 'EXTERNAL') {
            <label class="field">
              Partita IVA
              <input name="vatNumber" maxlength="30" [(ngModel)]="draft.vatNumber" />
            </label>
          }
          <label class="field">
            Responsabile
            <select name="managerId" [(ngModel)]="draft.managerId">
              <option [ngValue]="undefined">Nessuno</option>
              @for (m of managers(); track m.id) {
                <option [ngValue]="m.id">{{ m.lastName }} {{ m.firstName }}</option>
              }
            </select>
          </label>
          <label class="field">
            Account Orbita
            <select name="userId" [(ngModel)]="draft.userId">
              <option [ngValue]="undefined">Nessuno</option>
              @for (a of accounts(); track a.userId) {
                <option [ngValue]="a.userId">{{ a.displayName }} ({{ a.email }})</option>
              }
            </select>
          </label>
        </div>
        <label class="field">
          Competenze
          <input
            name="skills"
            maxlength="1000"
            placeholder="Java, analisi funzionale, inglese"
            [(ngModel)]="draft.skills"
          />
        </label>
        <label class="field">
          Note
          <textarea name="notes" rows="2" maxlength="2000" [(ngModel)]="draft.notes"></textarea>
        </label>
        @if (employee()) {
          <label class="check">
            <input type="checkbox" name="active" [(ngModel)]="draft.active" />
            Lavora ancora in azienda
          </label>
        }
        <div class="row">
          <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
            {{ employee() ? 'Salva' : 'Aggiungi' }}
          </button>
        </div>
      </form>
    </app-modal>
  `,
})
export class EmployeeEditor implements OnInit {
  private readonly api = inject(PersonaleService);

  readonly employee = input.required<EmployeeResponse | null>();
  /** Tutte le persone: servono a scegliere il responsabile. */
  readonly employees = input.required<EmployeeResponse[]>();
  readonly saved = output<EmployeeResponse>();
  readonly closed = output<void>();

  protected draft: EmployeeRequest = {
    kind: 'EMPLOYEE',
    firstName: '',
    lastName: '',
    active: true,
  };
  protected readonly accounts = signal<AccountOption[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly managers = computed(() => {
    const self = this.employee();
    return this.employees().filter(
      (e) => e.id !== self?.id && (e.active || e.id === self?.managerId),
    );
  });

  ngOnInit(): void {
    const e = this.employee();
    if (e) {
      this.draft = {
        kind: e.kind,
        firstName: e.firstName,
        lastName: e.lastName,
        email: e.email ?? undefined,
        phone: e.phone ?? undefined,
        taxCode: e.taxCode ?? undefined,
        vatNumber: e.vatNumber ?? undefined,
        jobTitle: e.jobTitle ?? undefined,
        skills: e.skills ?? undefined,
        managerId: e.managerId ?? undefined,
        userId: e.userId ?? undefined,
        notes: e.notes ?? undefined,
        active: e.active,
      };
    }
    this.api.employeeAccounts().subscribe({
      next: (list) => this.accounts.set(list),
      error: (error: unknown) => this.error.set(problemMessage(error)),
    });
  }

  protected save(): void {
    const employee = this.employee();
    const text = (value?: string) => value?.trim() || undefined;
    const body: EmployeeRequest = {
      ...this.draft,
      firstName: this.draft.firstName.trim(),
      lastName: this.draft.lastName.trim(),
      email: text(this.draft.email),
      phone: text(this.draft.phone),
      taxCode: text(this.draft.taxCode),
      vatNumber: text(this.draft.vatNumber),
      jobTitle: text(this.draft.jobTitle),
      skills: text(this.draft.skills),
      notes: text(this.draft.notes),
    };
    this.busy.set(true);
    this.error.set(null);
    const request = employee
      ? this.api.employeeUpdate({ id: employee.id, body })
      : this.api.employeeCreate({ body });
    request.subscribe({
      next: (saved) => this.saved.emit(saved),
      error: (error: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(error));
      },
    });
  }
}
