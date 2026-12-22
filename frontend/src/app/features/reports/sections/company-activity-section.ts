import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { ActivityResponse } from '@core/api/generated/models';
import { RegistroAttivitaService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime } from '@shared/util/format';

const PAGE = 100;
/** Limite delle API. */
const MAX = 500;

/** Chi ha fatto cosa nel back office dell'azienda, dalla voce più recente. */
@Component({
  selector: 'app-company-activity-section',
  imports: [Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Registro attività</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Quando</th>
            <th scope="col">Chi</th>
            <th scope="col">Cosa</th>
          </tr>
        </thead>
        <tbody>
          @for (a of entries(); track a.id) {
            <tr>
              <td>{{ dateTime(a.occurredAt) }}</td>
              <td>{{ a.actorName }}</td>
              <td>{{ a.summary }}</td>
            </tr>
          } @empty {
            <tr>
              <td colspan="3" class="muted">Nessuna attività registrata.</td>
            </tr>
          }
        </tbody>
      </table>
      @if (entries().length === limit() && limit() < max) {
        <div class="actions">
          <button class="btn btn--ghost" type="button" (click)="more()">Mostra altre</button>
        </div>
      }
    </div>
  `,
})
export class CompanyActivitySection implements OnInit {
  private readonly api = inject(RegistroAttivitaService);

  protected readonly max = MAX;
  protected readonly entries = signal<ActivityResponse[]>([]);
  protected readonly limit = signal(PAGE);
  protected readonly error = signal<string | null>(null);
  protected readonly dateTime = formatDateTime;

  ngOnInit(): void {
    this.load();
  }

  protected more(): void {
    this.limit.update((limit) => Math.min(limit + PAGE, MAX));
    this.load();
  }

  private load(): void {
    this.api.activityLatest({ limit: this.limit() }).subscribe({
      next: (entries) => this.entries.set(entries),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
