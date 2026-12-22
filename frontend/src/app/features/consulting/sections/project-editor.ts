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
import {
  ClientResponse,
  ConsultantOption,
  ProjectRequest,
  ProjectResponse,
} from '@core/api/generated/models';
import {
  ConsulenzaClientiService,
  ConsulenzaCommesseService,
  ConsulenzaImpostazioniService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Observable, forkJoin } from 'rxjs';
import { optional } from './labels';
import { WorkLine } from './work-line';
import { WorkLines } from './work-lines';

interface ProjectForm {
  clientId: string;
  managerId?: string;
  title: string;
  purchaseOrder: string;
  startsOn: string;
  endsOn: string;
  notes: string;
  confirmHours: boolean;
}

/** Commessa: cliente, responsabile, persone assegnate con tariffa, periodo e budget. */
@Component({
  selector: 'app-project-editor',
  imports: [FormsModule, Alert, WorkLines],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <div class="page-header">
        <h2>
          {{ project() ? 'Commessa ' + project()!.number : 'Nuova commessa' }}
          @if (closedProject()) {
            <span class="badge">Chiusa</span>
          }
        </h2>
        <button class="btn btn--ghost" type="button" (click)="closed.emit()">
          Torna alle commesse
        </button>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (form(); as v) {
        <form class="stack" #f="ngForm" (ngSubmit)="save()">
          <fieldset class="card stack" [disabled]="closedProject()">
            <legend>Dati</legend>
            <div class="grid-2">
              <label class="field">
                Titolo
                <input name="title" required maxlength="200" [(ngModel)]="v.title" />
              </label>
              <label class="field">
                Cliente
                <select name="clientId" required [(ngModel)]="v.clientId">
                  <option value="" disabled>Scegli</option>
                  @for (c of clients(); track c.id) {
                    <option [value]="c.id">{{ c.name }}</option>
                  }
                </select>
              </label>
              <label class="field">
                Responsabile
                <select name="managerId" [(ngModel)]="v.managerId">
                  <option [ngValue]="undefined">Nessuno</option>
                  @for (c of managers(); track c.id) {
                    <option [ngValue]="c.id">{{ c.name }}</option>
                  }
                </select>
              </label>
              <label class="field">
                Numero d’ordine del cliente
                <input name="purchaseOrder" maxlength="100" [(ngModel)]="v.purchaseOrder" />
              </label>
              <label class="field">
                Dal
                <input name="startsOn" type="date" [(ngModel)]="v.startsOn" />
              </label>
              <label class="field">
                Al
                <input name="endsOn" type="date" [(ngModel)]="v.endsOn" />
              </label>
            </div>
            <label class="field">
              Note
              <textarea name="notes" rows="2" maxlength="2000" [(ngModel)]="v.notes"></textarea>
            </label>
            <label class="check">
              <input type="checkbox" name="confirmHours" [(ngModel)]="v.confirmHours" />
              Il cliente conferma le ore prima della fattura
            </label>
          </fieldset>
          <fieldset class="card stack" [disabled]="closedProject()">
            <legend>Persone e budget</legend>
            <app-work-lines
              [(lines)]="lines"
              [consultants]="consultants()"
              [dates]="true"
              [disabled]="closedProject()"
            />
            <p class="muted">
              L’impegno è la parte del tempo della persona prevista sulla riga e serve al report dei
              consulenti liberi. Se manca, il budget rimasto si divide fino alla fine del periodo.
            </p>
          </fieldset>
          <div class="row">
            @if (!closedProject()) {
              <button
                class="btn btn--primary"
                type="submit"
                [disabled]="busy() || f.invalid || !complete()"
              >
                Salva
              </button>
            }
            @if (project(); as p) {
              @if (p.status === 'ACTIVE') {
                <button class="btn" type="button" [disabled]="busy()" (click)="finish(p)">
                  Chiudi la commessa
                </button>
              } @else {
                <button class="btn" type="button" [disabled]="busy()" (click)="reopen(p)">
                  Riapri la commessa
                </button>
              }
            }
          </div>
        </form>
      }
    </div>
  `,
})
export class ProjectEditor implements OnInit {
  private readonly api = inject(ConsulenzaCommesseService);
  private readonly clientsApi = inject(ConsulenzaClientiService);
  private readonly settingsApi = inject(ConsulenzaImpostazioniService);

  /** Commessa da aprire; nulla per crearne una nuova. */
  readonly initial = input.required<ProjectResponse | null>();
  readonly closed = output<void>();

  protected readonly project = signal<ProjectResponse | null>(null);
  protected readonly form = signal<ProjectForm | null>(null);
  protected readonly lines = signal<WorkLine[]>([]);
  protected readonly allClients = signal<ClientResponse[]>([]);
  protected readonly consultants = signal<ConsultantOption[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected readonly clients = computed(() =>
    this.allClients().filter((c) => c.active || c.id === this.project()?.clientId),
  );
  protected readonly managers = computed(() =>
    this.consultants().filter((c) => c.active || c.id === this.project()?.managerId),
  );
  protected readonly closedProject = computed(() => this.project()?.status === 'CLOSED');
  protected readonly complete = computed(() =>
    this.lines().every((l) => l.description.trim() && l.rate !== null && l.quantity !== null),
  );

  ngOnInit(): void {
    forkJoin({
      clients: this.clientsApi.clientCompanyList(),
      consultants: this.settingsApi.consultingSettingsConsultants(),
    }).subscribe({
      next: ({ clients, consultants }) => {
        this.allClients.set(clients);
        this.consultants.set(consultants);
        const project = this.initial();
        if (project) {
          this.show(project);
        } else {
          this.form.set({
            clientId: '',
            title: '',
            purchaseOrder: '',
            startsOn: '',
            endsOn: '',
            notes: '',
            confirmHours: false,
          });
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(): void {
    const form = this.form();
    if (!form) {
      return;
    }
    const body: ProjectRequest = {
      clientId: form.clientId,
      managerId: form.managerId,
      title: form.title.trim(),
      purchaseOrder: optional(form.purchaseOrder),
      startsOn: optional(form.startsOn),
      endsOn: optional(form.endsOn),
      notes: optional(form.notes),
      confirmHours: form.confirmHours,
      lines: this.lines().map((l) => ({
        id: l.id,
        employeeId: l.employeeId,
        description: l.description.trim(),
        unit: l.unit,
        rate: l.rate ?? 0,
        budget: l.quantity ?? 0,
        startsOn: optional(l.startsOn),
        endsOn: optional(l.endsOn),
        allocationPercent: l.allocationPercent ?? undefined,
      })),
    };
    const id = this.project()?.id;
    this.run(
      id ? this.api.projectUpdate({ id, body }) : this.api.projectCreate({ body }),
      'Commessa salvata.',
    );
  }

  protected finish(project: ProjectResponse): void {
    if (confirm(`Chiudere la commessa ${project.number}? Si può riaprire.`)) {
      this.run(this.api.projectClose({ id: project.id }), 'Commessa chiusa.');
    }
  }

  protected reopen(project: ProjectResponse): void {
    this.run(this.api.projectReopen({ id: project.id }), 'Commessa riaperta.');
  }

  private show(project: ProjectResponse): void {
    this.project.set(project);
    this.form.set({
      clientId: project.clientId,
      managerId: project.managerId ?? undefined,
      title: project.title,
      purchaseOrder: project.purchaseOrder ?? '',
      startsOn: project.startsOn ?? '',
      endsOn: project.endsOn ?? '',
      notes: project.notes ?? '',
      confirmHours: project.confirmHours,
    });
    this.lines.set(
      project.lines.map((l) => ({
        id: l.id,
        employeeId: l.employeeId ?? undefined,
        description: l.description,
        unit: l.unit,
        rate: l.rate,
        quantity: l.budget,
        startsOn: l.startsOn ?? '',
        endsOn: l.endsOn ?? '',
        allocationPercent: l.allocationPercent,
        usedHours: l.usedHours,
        used: l.used,
      })),
    );
  }

  private run(request: Observable<ProjectResponse>, message: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: (project) => {
        this.busy.set(false);
        this.show(project);
        this.notice.set(message);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
