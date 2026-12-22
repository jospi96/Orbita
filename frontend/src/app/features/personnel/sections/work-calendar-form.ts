import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ClosureDto, WorkCalendarDto } from '@core/api/generated/models';
import { PersonaleFerieECalendarioService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

type WeekDay = WorkCalendarDto['workDays'][number];

const WEEK: readonly { code: WeekDay; label: string }[] = [
  { code: 'MONDAY', label: 'Lunedì' },
  { code: 'TUESDAY', label: 'Martedì' },
  { code: 'WEDNESDAY', label: 'Mercoledì' },
  { code: 'THURSDAY', label: 'Giovedì' },
  { code: 'FRIDAY', label: 'Venerdì' },
  { code: 'SATURDAY', label: 'Sabato' },
  { code: 'SUNDAY', label: 'Domenica' },
];

/** Giorni di lavoro della settimana e chiusure dell'azienda. */
@Component({
  selector: 'app-work-calendar-form',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="card stack" #f="ngForm" (ngSubmit)="save()">
      <h2>Calendario di lavoro</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (saved()) {
        <app-alert tone="success">Calendario salvato.</app-alert>
      }
      <fieldset>
        <legend>Giorni in cui si lavora</legend>
        <div class="row">
          @for (d of week; track d.code) {
            <label class="check">
              <input
                type="checkbox"
                [name]="d.code"
                [ngModel]="days().includes(d.code)"
                (ngModelChange)="toggle(d.code, $event)"
              />
              {{ d.label }}
            </label>
          }
        </div>
      </fieldset>
      <fieldset class="stack">
        <legend>Chiusure</legend>
        <p class="muted">
          Le feste nazionali ci sono già: aggiungi il patrono e le chiusure aziendali, anno per
          anno.
        </p>
        @for (c of closures(); track $index) {
          <div class="row">
            <label class="field">
              Giorno
              <input [name]="'day' + $index" type="date" required [(ngModel)]="c.day" />
            </label>
            <label class="field name">
              Nome
              <input [name]="'name' + $index" maxlength="100" required [(ngModel)]="c.name" />
            </label>
            <button class="btn btn--danger" type="button" (click)="remove($index)">Togli</button>
          </div>
        }
        <div class="row">
          <button class="btn" type="button" (click)="add()">Aggiungi una chiusura</button>
        </div>
      </fieldset>
      <div class="row">
        <button
          class="btn btn--primary"
          type="submit"
          [disabled]="busy() || f.invalid || !days().length"
        >
          Salva il calendario
        </button>
      </div>
    </form>
  `,
  styles: `
    h2 {
      margin: 0;
    }
    fieldset {
      margin: 0;
      padding: 0;
      border: 0;
    }
    legend {
      padding: 0;
      font-weight: 500;
    }
    .name {
      flex: 1 1 12rem;
      max-width: 24rem;
    }
  `,
})
export class WorkCalendarForm {
  private readonly api = inject(PersonaleFerieECalendarioService);

  protected readonly week = WEEK;
  protected readonly days = signal<WeekDay[]>([]);
  protected readonly closures = signal<ClosureDto[]>([]);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.leaveAccountWorkCalendar().subscribe({
      next: (calendar) => this.show(calendar),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected toggle(day: WeekDay, on: boolean): void {
    this.days.update((days) => (on ? [...days, day] : days.filter((d) => d !== day)));
  }

  protected add(): void {
    this.closures.update((list) => [...list, { day: '', name: '' }]);
  }

  protected remove(index: number): void {
    this.closures.update((list) => list.filter((_, i) => i !== index));
  }

  protected save(): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    const body: WorkCalendarDto = {
      workDays: this.days(),
      closures: this.closures().map((c) => ({ day: c.day, name: c.name.trim() })),
    };
    this.api.leaveAccountUpdateWorkCalendar({ body }).subscribe({
      next: (calendar) => {
        this.busy.set(false);
        this.saved.set(true);
        this.show(calendar);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private show(calendar: WorkCalendarDto): void {
    this.days.set(calendar.workDays);
    this.closures.set(calendar.closures);
  }
}
