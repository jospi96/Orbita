import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ProjectResponse } from '@core/api/generated/models';
import { ConsulenzaCommesseService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate, formatMoney } from '@shared/util/format';
import { ProjectEditor } from './project-editor';

/** Commesse con chi ci lavora e il budget. */
@Component({
  selector: 'app-projects-section',
  imports: [FormsModule, Alert, ProjectEditor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (editing(); as target) {
      <app-project-editor [initial]="target.project" (closed)="close()" />
    } @else {
      <div class="stack">
        <div class="head">
          <div class="filters-row">
            <label class="field">
              Cerca
              <input
                type="search"
                placeholder="Numero, cliente, titolo o persona"
                [ngModel]="query()"
                (ngModelChange)="query.set($event)"
              />
            </label>
            <label class="check">
              <input
                type="checkbox"
                [ngModel]="finished()"
                (ngModelChange)="finished.set($event)"
              />
              Mostra anche le chiuse
            </label>
          </div>
          <button class="btn btn--primary" type="button" (click)="editing.set({ project: null })">
            Nuova commessa
          </button>
        </div>
        <div class="card">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Numero</th>
                <th scope="col">Cliente</th>
                <th scope="col">Titolo</th>
                <th scope="col">Persone</th>
                <th scope="col">Fine</th>
                <th scope="col" class="num">Budget</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (p of visible(); track p.id) {
                <tr>
                  <td>
                    <strong>{{ p.number }}</strong>
                    @if (p.status === 'CLOSED') {
                      <span class="badge">Chiusa</span>
                    }
                  </td>
                  <td>{{ p.clientName }}</td>
                  <td>{{ p.title }}</td>
                  <td>{{ people(p) }}</td>
                  <td>{{ p.endsOn ? date(p.endsOn) : '' }}</td>
                  <td class="num">
                    @if (p.budgetAlert) {
                      <span class="badge badge--warning">In esaurimento</span>
                    }
                    {{ money(p.total) }}
                  </td>
                  <td class="actions">
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="editing.set({ project: p })"
                    >
                      Apri
                    </button>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="7" class="muted">
                    {{
                      projects().length
                        ? 'Nessuna commessa trovata.'
                        : 'Nessuna commessa ancora: ne nasce una da ogni offerta accettata.'
                    }}
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </div>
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
    .num {
      text-align: right;
      white-space: nowrap;
    }
  `,
})
export class ProjectsSection {
  private readonly api = inject(ConsulenzaCommesseService);

  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected readonly projects = signal<ProjectResponse[]>([]);
  protected readonly query = signal('');
  protected readonly finished = signal(false);
  /** Commessa aperta; `project` nullo per una nuova. */
  protected readonly editing = signal<{ project: ProjectResponse | null } | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly visible = computed(() => {
    const words = this.query().toLowerCase().split(/\s+/).filter(Boolean);
    return this.projects().filter((p) => {
      const text = [p.number, p.clientName, p.title, this.people(p)].join(' ').toLowerCase();
      return (p.status === 'ACTIVE' || this.finished()) && words.every((w) => text.includes(w));
    });
  });

  constructor() {
    this.load();
  }

  protected people(project: ProjectResponse): string {
    return [...new Set(project.lines.map((l) => l.employeeName).filter(Boolean))].join(', ');
  }

  protected close(): void {
    this.editing.set(null);
    this.load();
  }

  private load(): void {
    this.api.projectList().subscribe({
      next: (list) => this.projects.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
