import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { catchError, of } from 'rxjs';
import { ActivityResponse } from '@core/api/generated/models';
import {
  ImpostazioniPiattaformaService,
  PiattaformaTenantService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Registro delle modifiche fatte dagli amministratori, filtrabile per salone. */
@Component({
  selector: 'app-activity-section',
  imports: [FormsModule, Alert, DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <div class="row">
        <label class="field">
          Salone
          <select [ngModel]="tenantId()" (ngModelChange)="filter($event)">
            <option [ngValue]="null">Tutti</option>
            @for (t of tenants(); track t.id) {
              <option [ngValue]="t.id">{{ t.name }}</option>
            }
          </select>
        </label>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Quando</th>
              <th scope="col">Chi</th>
              <th scope="col">Salone</th>
              <th scope="col">Cosa</th>
            </tr>
          </thead>
          <tbody>
            @for (a of entries(); track a.id) {
              <tr>
                <td>{{ a.occurredAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                <td>{{ a.actorName }}</td>
                <td>{{ a.tenantId ? (tenantNames().get(a.tenantId) ?? '-') : 'Piattaforma' }}</td>
                <td>{{ a.summary }}</td>
              </tr>
            } @empty {
              <tr>
                <td colspan="4" class="muted">Nessuna attività registrata.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
  `,
})
export class ActivitySection {
  private readonly api = inject(ImpostazioniPiattaformaService);

  protected readonly tenants = toSignal(
    inject(PiattaformaTenantService)
      .platformTenantList()
      .pipe(catchError(() => of([]))),
    { initialValue: [] },
  );
  protected readonly tenantNames = computed(
    () => new Map(this.tenants().map((t) => [t.id, t.name] as const)),
  );
  protected readonly tenantId = signal<string | null>(null);
  protected readonly entries = signal<ActivityResponse[]>([]);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected filter(tenantId: string | null): void {
    this.tenantId.set(tenantId);
    this.load();
  }

  private load(): void {
    this.error.set(null);
    this.api.platformSettingsActivity({ tenantId: this.tenantId(), limit: 100 }).subscribe({
      next: (list) => this.entries.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
