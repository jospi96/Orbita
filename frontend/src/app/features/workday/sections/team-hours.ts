import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TimesheetResponse, TimesheetSummary } from '@core/api/generated/models';
import { ConsulenzaApprovazioneOreService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime } from '@shared/util/format';
import { Cells, hoursWarnings, toCells } from './hours';
import { HoursGrid } from './hours-grid';
import { HOURS_STATUS, formatHours, monthLabel } from './labels';
import { ReasonDialog } from './reason-dialog';

/** Mesi di ore mandati dal gruppo: si aprono, si approvano o si rimandano indietro. */
@Component({
  selector: 'app-team-hours',
  imports: [FormsModule, Alert, HoursGrid, ReasonDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (consulting || list().length) {
      <div class="card stack">
        <div class="head">
          <h2>Ore da approvare</h2>
          <label class="check">
            <input type="checkbox" [ngModel]="done()" (ngModelChange)="done.set($event)" />
            Mostra anche quelle approvate nell’ultimo anno
          </label>
        </div>
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (notice(); as message) {
          <app-alert tone="success">{{ message }}</app-alert>
        }
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Persona</th>
              <th scope="col">Mese</th>
              <th scope="col" class="num">Ore</th>
              <th scope="col">Mandate il</th>
              <th scope="col">Stato</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (s of visible(); track s.id) {
              <tr>
                <td>{{ s.employeeName }}</td>
                <td>{{ month(s.month) }}</td>
                <td class="num">{{ number(s.totalHours) }}</td>
                <td>{{ s.submittedAt ? dateTime(s.submittedAt) : '' }}</td>
                <td>
                  <span [class]="statuses[s.status].badge">{{ statuses[s.status].label }}</span>
                </td>
                <td class="actions">
                  <button class="btn btn--small" type="button" (click)="toggle(s)">
                    {{ sheet()?.id === s.id ? 'Chiudi' : 'Apri' }}
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="6" class="muted">Nessun mese in attesa.</td>
              </tr>
            }
          </tbody>
        </table>
        @if (sheet(); as s) {
          <h3>{{ s.employeeName }}, {{ month(s.month) }}</h3>
          @for (text of warnings(); track text) {
            <p class="muted">{{ text }}</p>
          }
          <app-hours-grid [sheet]="s" [(cells)]="cells" [readonly]="true" />
          <div class="row">
            @if (s.status === 'SUBMITTED') {
              <button
                class="btn btn--primary"
                type="button"
                [disabled]="busy()"
                (click)="decide(s, true)"
              >
                Approva
              </button>
            }
            <button
              class="btn btn--danger"
              type="button"
              [disabled]="busy()"
              (click)="rejecting.set(s)"
            >
              {{ s.status === 'APPROVED' ? 'Riapri per una correzione' : 'Chiedi una correzione' }}
            </button>
          </div>
        }
      </div>
    }
    @if (rejecting(); as s) {
      <app-reason-dialog
        [label]="'Ore da correggere, ' + s.employeeName"
        action="Rimanda indietro"
        (confirmed)="decide(s, false, $event)"
        (closed)="rejecting.set(null)"
      />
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
    h2,
    h3 {
      margin: 0;
    }
    .num {
      text-align: right;
    }
  `,
})
export class TeamHours {
  private readonly api = inject(ConsulenzaApprovazioneOreService);

  /** Senza Consulenza nessuno scrive ore: la scheda resta nascosta. */
  protected readonly consulting = inject(AuthSession).canAny([
    'TIMESHEET_OWN',
    'CONSULTING_MANAGE',
    'CONSULTING_LEAD',
  ]);
  protected readonly statuses = HOURS_STATUS;
  protected readonly month = monthLabel;
  protected readonly number = formatHours;
  protected readonly dateTime = formatDateTime;
  protected readonly list = signal<TimesheetSummary[]>([]);
  protected readonly done = signal(false);
  protected readonly sheet = signal<TimesheetResponse | null>(null);
  protected readonly cells = signal<Cells>({});
  protected readonly rejecting = signal<TimesheetResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected readonly visible = computed(() =>
    this.list().filter((s) => this.done() || s.status === 'SUBMITTED'),
  );
  protected readonly warnings = computed(() => {
    const sheet = this.sheet();
    return sheet ? hoursWarnings(sheet, this.cells()) : [];
  });

  constructor() {
    this.load();
  }

  protected toggle(summary: TimesheetSummary): void {
    this.error.set(null);
    this.notice.set(null);
    if (this.sheet()?.id === summary.id) {
      this.sheet.set(null);
      return;
    }
    this.api.teamTimesheetGet({ id: summary.id }).subscribe({
      next: (sheet) => {
        this.cells.set(toCells(sheet.entries));
        this.sheet.set(sheet);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected decide(sheet: TimesheetResponse, approved: boolean, reason?: string): void {
    if (!sheet.id) {
      return;
    }
    this.rejecting.set(null);
    this.busy.set(true);
    this.error.set(null);
    this.api
      .teamTimesheetDecide({ id: sheet.id, body: { approved, reason: reason || undefined } })
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.sheet.set(null);
          this.notice.set(
            `Ore di ${sheet.employeeName} ${approved ? 'approvate' : 'rimandate indietro'}.`,
          );
          this.load();
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }

  private load(): void {
    this.api.teamTimesheetTeam().subscribe({
      next: (list) => this.list.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
