import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ReportScheduleRequest, ReportScheduleResponse } from '@core/api/generated/models';
import { ReportInviiProgrammatiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Observable } from 'rxjs';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate, formatDateTime } from '@shared/util/format';
import { FORMAT_LABELS, FREQUENCY_LABELS, REPORT_GROUPS } from './report-options';

/** Report che partono da soli via email. */
@Component({
  selector: 'app-schedules-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="page-header">
        <h2>Invii via email</h2>
        @if (!form()) {
          <button class="btn btn--primary" type="button" (click)="edit(null)">Nuovo invio</button>
        }
      </div>
      <p class="muted">
        Il report parte dopo le 7 di mattina e riguarda l'ultimo giorno, settimana o mese completo.
        Quelli di magazzino mostrano la situazione del momento.
      </p>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <p role="status">{{ message }}</p>
      }
      @if (form(); as f) {
        <form class="stack" (ngSubmit)="save()">
          <div class="row">
            <label class="field"
              >Report
              <select name="type" [(ngModel)]="f.type">
                @for (g of groups; track g.label) {
                  <optgroup [label]="g.label">
                    @for (r of g.reports; track r.type) {
                      <option [value]="r.type">{{ r.label }}</option>
                    }
                  </optgroup>
                }
              </select>
            </label>
            <label class="field"
              >Quando
              <select name="frequency" [(ngModel)]="f.frequency">
                @for (o of frequencies; track o[0]) {
                  <option [value]="o[0]">{{ o[1] }}</option>
                }
              </select>
            </label>
            <label class="field"
              >Formato
              <select name="format" [(ngModel)]="f.format">
                @for (o of formats; track o[0]) {
                  <option [value]="o[0]">{{ o[1] }}</option>
                }
              </select>
            </label>
          </div>
          <label class="field"
            >Destinatari, separati da virgola
            <input
              name="recipients"
              required
              placeholder="titolare@esempio.it, commercialista@esempio.it"
              [(ngModel)]="recipients"
            />
          </label>
          <label class="check"
            ><input name="enabled" type="checkbox" [(ngModel)]="f.enabled" /> Attivo</label
          >
          <div class="actions">
            <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
            <button class="btn btn--ghost" type="button" (click)="form.set(null)">Annulla</button>
          </div>
        </form>
      }
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Report</th>
            <th scope="col">Quando</th>
            <th scope="col">Destinatari</th>
            <th scope="col">Prossimo invio</th>
            <th scope="col">Ultimo invio</th>
            <th scope="col"><span class="visually-hidden">Azioni</span></th>
          </tr>
        </thead>
        <tbody>
          @for (s of schedules(); track s.id) {
            <tr>
              <td>{{ s.title }} ({{ formatLabels[s.format] }})</td>
              <td>{{ frequencyLabels[s.frequency] }}</td>
              <td>{{ s.recipients.join(', ') }}</td>
              <td>
                @if (s.enabled) {
                  {{ date(s.nextRunOn) }}
                } @else {
                  <span class="badge">Sospeso</span>
                }
              </td>
              <td>
                {{ s.lastRunAt ? dateTime(s.lastRunAt) : 'Mai' }}
                @if (s.lastError) {
                  <span class="badge badge--danger">Non riuscito: {{ s.lastError }}</span>
                }
              </td>
              <td>
                <div class="actions">
                  <button
                    class="btn btn--ghost btn--small"
                    type="button"
                    [disabled]="busy()"
                    (click)="sendNow(s)"
                  >
                    Invia ora
                  </button>
                  <button class="btn btn--ghost btn--small" type="button" (click)="edit(s)">
                    Modifica
                  </button>
                  <button
                    class="btn btn--danger btn--small"
                    type="button"
                    [disabled]="busy()"
                    (click)="remove(s)"
                  >
                    Elimina
                  </button>
                </div>
              </td>
            </tr>
          } @empty {
            <tr>
              <td colspan="6" class="muted">Nessun invio programmato.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class SchedulesSection implements OnInit {
  private readonly api = inject(ReportInviiProgrammatiService);

  protected readonly groups = REPORT_GROUPS;
  protected readonly frequencyLabels = FREQUENCY_LABELS;
  protected readonly formatLabels = FORMAT_LABELS;
  protected readonly frequencies = Object.entries(FREQUENCY_LABELS);
  protected readonly formats = Object.entries(FORMAT_LABELS);
  protected readonly date = formatDate;
  protected readonly dateTime = formatDateTime;

  protected readonly schedules = signal<ReportScheduleResponse[]>([]);
  protected readonly form = signal<ReportScheduleRequest | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected recipients = '';
  private editing: string | null = null;

  ngOnInit(): void {
    this.load();
  }

  protected edit(schedule: ReportScheduleResponse | null): void {
    this.editing = schedule?.id ?? null;
    this.recipients = schedule?.recipients.join(', ') ?? '';
    this.notice.set(null);
    this.form.set({
      type: schedule?.type ?? 'SALES_BY_PERIOD',
      format: schedule?.format ?? 'XLSX',
      frequency: schedule?.frequency ?? 'WEEKLY',
      recipients: [],
      enabled: schedule?.enabled ?? true,
    });
  }

  protected save(): void {
    const recipients = this.recipients.split(/[\s,;]+/).filter(Boolean);
    const body: ReportScheduleRequest = { ...this.form()!, recipients };
    const request = this.editing
      ? this.api.reportScheduleUpdate({ id: this.editing, body })
      : this.api.reportScheduleCreate({ body });
    this.run(request, 'Invio salvato.', () => this.form.set(null));
  }

  protected sendNow(schedule: ReportScheduleResponse): void {
    this.run(
      this.api.reportScheduleSendNow({ id: schedule.id }),
      `Report in partenza per ${schedule.recipients.join(', ')}.`,
    );
  }

  protected remove(schedule: ReportScheduleResponse): void {
    this.run(this.api.reportScheduleDelete({ id: schedule.id }), 'Invio eliminato.');
  }

  private run(request: Observable<unknown>, done: string, after?: () => void): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.notice.set(done);
        after?.();
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.reportScheduleList().subscribe({
      next: (schedules) => this.schedules.set(schedules),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
