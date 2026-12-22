import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { TimesheetResponse } from '@core/api/generated/models';
import { ConsulenzaLeMieOreService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Icon } from '@shared/ui/icon/icon';
import { isoDay } from '@shared/util/format';
import { Observable, switchMap } from 'rxjs';
import { Cells, fillEmptyDays, hoursWarnings, shownWorks, toCells, toEntries } from './hours';
import { HoursGrid } from './hours-grid';
import { HOURS_STATUS, monthLabel } from './labels';

/** Le ore di un mese: si scrivono, si salvano e si mandano al responsabile. */
@Component({
  selector: 'app-my-hours',
  imports: [Alert, Icon, HoursGrid],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <div class="row month">
        <button class="btn" type="button" aria-label="Mese precedente" (click)="move(-1)">
          <app-icon name="chevron-left" />
        </button>
        <h2>{{ label() }}</h2>
        <button class="btn" type="button" aria-label="Mese successivo" (click)="move(1)">
          <app-icon name="chevron-right" />
        </button>
        @if (sheet(); as s) {
          <span [class]="statuses[s.status].badge">{{ statuses[s.status].label }}</span>
        }
      </div>
      @if (sheet(); as s) {
        @if (s.status === 'REJECTED') {
          <app-alert>
            {{ s.decidedBy }} ti chiede di correggere le ore e rimandarle.
            @if (s.reason) {
              Motivo: {{ s.reason }}
            }
          </app-alert>
        }
        @if (editable() && !works().length) {
          <p class="muted">
            Non hai commesse assegnate in questo mese. Se manca qualcosa, chiedi al tuo
            responsabile.
          </p>
        }
        @if (editable()) {
          <div class="row">
            @if (fillable().length) {
              <label class="field">
                Compila i giorni vuoti con
                <select #fillSelect (change)="fill(fillSelect.value); fillSelect.value = ''">
                  <option value="" disabled selected>Scegli il lavoro</option>
                  @for (w of fillable(); track w.id) {
                    <option [value]="w.id">
                      {{ w.name }}{{ w.project ? ', ' + w.project : '' }}
                    </option>
                  }
                </select>
              </label>
            }
            @if (hidden().length) {
              <label class="field">
                Aggiungi un’attività interna
                <select #addSelect (change)="add(addSelect.value); addSelect.value = ''">
                  <option value="" disabled selected>Scegli l’attività</option>
                  @for (w of hidden(); track w.id) {
                    <option [value]="w.id">{{ w.name }}</option>
                  }
                </select>
              </label>
            }
          </div>
        }
        <div class="card">
          <app-hours-grid
            [sheet]="s"
            [(cells)]="cells"
            [readonly]="!editable()"
            [added]="added()"
          />
        </div>
      }
      <!-- In fondo, accanto ai pulsanti: il mese è lungo e in cima non si vedrebbero. -->
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (sheet(); as s) {
        <div class="row">
          @if (editable()) {
            <button class="btn" type="button" [disabled]="busy() || !dirty()" (click)="save()">
              Salva
            </button>
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy() || future()"
              (click)="submit(s)"
            >
              Manda per l’approvazione
            </button>
          } @else if (s.status === 'SUBMITTED') {
            <button class="btn" type="button" [disabled]="busy()" (click)="withdraw()">
              Riprendi e correggi
            </button>
          }
        </div>
      }
    </div>
  `,
  styles: `
    .month h2 {
      min-width: 10rem;
      margin: 0;
      text-align: center;
    }
    .month h2::first-letter {
      text-transform: uppercase;
    }
    .field {
      min-width: 16rem;
    }
  `,
})
export class MyHours {
  private readonly api = inject(ConsulenzaLeMieOreService);

  protected readonly statuses = HOURS_STATUS;
  protected readonly month = signal(firstOfMonth(new Date()));
  protected readonly label = computed(() => monthLabel(this.month()));
  protected readonly future = computed(() => this.month() > isoDay(new Date()));
  protected readonly sheet = signal<TimesheetResponse | null>(null);
  protected readonly cells = signal<Cells>({});
  protected readonly added = signal<readonly string[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected readonly editable = computed(() => {
    const status = this.sheet()?.status;
    return status === 'DRAFT' || status === 'REJECTED';
  });
  protected readonly works = computed(() =>
    shownWorks(this.sheet()?.works ?? [], this.cells(), this.added()),
  );
  protected readonly fillable = computed(() => this.works().filter((w) => w.open));
  protected readonly hidden = computed(() =>
    (this.sheet()?.works ?? []).filter((w) => !this.works().includes(w)),
  );
  protected readonly dirty = computed(
    () => serialize(this.cells()) !== serialize(toCells(this.sheet()?.entries ?? [])),
  );

  constructor() {
    this.load();
  }

  protected move(months: number): void {
    if (this.dirty() && !confirm('Ci sono ore non salvate: cambiare mese senza salvarle?')) {
      return;
    }
    const date = new Date(`${this.month()}T00:00:00`);
    date.setMonth(date.getMonth() + months);
    this.month.set(isoDay(date));
    this.load();
  }

  protected fill(workId: string): void {
    const sheet = this.sheet();
    const work = sheet?.works.find((w) => w.id === workId);
    if (sheet && work) {
      this.cells.set(fillEmptyDays(sheet, this.cells(), work));
    }
  }

  protected add(workId: string): void {
    this.added.update((ids) => [...ids, workId]);
  }

  protected save(): void {
    this.run(this.saved(), 'Ore salvate.');
  }

  protected submit(sheet: TimesheetResponse): void {
    const warnings = hoursWarnings(sheet, this.cells());
    const question = warnings.length
      ? `${warnings.join(' ')} Mandare lo stesso?`
      : `Mandare le ore di ${this.label()}? Dopo non si modificano più.`;
    if (confirm(question)) {
      const month = this.month();
      this.run(
        this.saved().pipe(switchMap(() => this.api.myTimesheetSubmit({ month }))),
        'Ore mandate al responsabile.',
      );
    }
  }

  protected withdraw(): void {
    this.run(
      this.api.myTimesheetWithdraw({ month: this.month() }),
      'Ore riprese: correggile e rimandale.',
    );
  }

  private saved(): Observable<TimesheetResponse> {
    return this.api.myTimesheetSave({
      month: this.month(),
      body: { entries: toEntries(this.cells()) },
    });
  }

  private load(): void {
    this.sheet.set(null);
    this.cells.set({});
    this.added.set([]);
    this.run(this.api.myTimesheetMine({ month: this.month() }), null);
  }

  private run(request: Observable<TimesheetResponse>, message: string | null): void {
    const month = this.month();
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: (sheet) => {
        this.busy.set(false);
        // Risposta di un mese da cui ci si è già spostati.
        if (month !== this.month()) {
          return;
        }
        this.sheet.set(sheet);
        this.cells.set(toCells(sheet.entries));
        this.notice.set(message);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}

function firstOfMonth(date: Date): string {
  return isoDay(new Date(date.getFullYear(), date.getMonth(), 1));
}

function serialize(cells: Cells): string {
  return JSON.stringify(Object.entries(cells).sort());
}
