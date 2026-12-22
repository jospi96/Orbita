import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AbsenceRequest } from '@core/api/generated/models';
import { isoDay } from '@shared/util/format';
import { LEAVE_TYPES, LeaveType } from './labels';

/** Campi di un'assenza, per chiederla o registrarla. */
@Component({
  selector: 'app-leave-form',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="stack" #f="ngForm" (ngSubmit)="submit()">
      <div class="grid-2">
        <label class="field">
          Motivo
          <select name="type" [ngModel]="type()" (ngModelChange)="type.set($event)">
            @for (t of types; track t.code) {
              <option [value]="t.code">{{ t.label }}</option>
            }
          </select>
        </label>
        <label class="field">
          Durata
          <select name="hourly" [ngModel]="hourly()" (ngModelChange)="hourly.set($event)">
            <option [ngValue]="false">Giornate intere</option>
            <option [ngValue]="true">Alcune ore di un giorno</option>
          </select>
        </label>
        <label class="field">
          {{ hourly() ? 'Giorno' : 'Dal' }}
          <input
            name="startsOn"
            type="date"
            required
            [ngModel]="startsOn()"
            (ngModelChange)="moveStart($event)"
          />
        </label>
        @if (hourly()) {
          <label class="field">
            Ore
            <input
              name="hours"
              type="number"
              min="0.5"
              max="24"
              step="0.5"
              required
              [ngModel]="hours()"
              (ngModelChange)="hours.set($event)"
            />
          </label>
        } @else {
          <label class="field">
            Al, compreso
            <input
              name="endsOn"
              type="date"
              required
              [min]="startsOn()"
              [ngModel]="endsOn()"
              (ngModelChange)="endsOn.set($event)"
            />
          </label>
        }
      </div>
      @if (type() === 'SICKNESS') {
        <label class="field">
          Numero di protocollo del certificato
          <input
            name="certificate"
            maxlength="50"
            [ngModel]="certificate()"
            (ngModelChange)="certificate.set($event)"
          />
          <small>Non scrivere la diagnosi: basta il numero.</small>
        </label>
      } @else {
        <label class="field">
          Nota
          <input
            name="note"
            maxlength="500"
            [ngModel]="note()"
            (ngModelChange)="note.set($event)"
          />
        </label>
      }
      <div class="row">
        <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
          {{ type() === 'SICKNESS' && sickAction() ? sickAction() : action() }}
        </button>
      </div>
    </form>
  `,
})
export class LeaveForm {
  readonly action = input.required<string>();
  /** Testo del pulsante per la malattia, che non si chiede ma si comunica. */
  readonly sickAction = input<string>();
  readonly busy = input(false);
  readonly sent = output<AbsenceRequest>();

  protected readonly types = LEAVE_TYPES;
  protected readonly type = signal<LeaveType>('VACATION');
  protected readonly hourly = signal(false);
  protected readonly startsOn = signal(isoDay(new Date()));
  protected readonly endsOn = signal(isoDay(new Date()));
  protected readonly hours = signal<number | null>(null);
  protected readonly certificate = signal('');
  protected readonly note = signal('');

  protected moveStart(day: string): void {
    this.startsOn.set(day);
    if (this.endsOn() < day) {
      this.endsOn.set(day);
    }
  }

  protected submit(): void {
    this.sent.emit({
      type: this.type(),
      startsOn: this.startsOn(),
      endsOn: this.hourly() ? this.startsOn() : this.endsOn(),
      hours: this.hourly() ? (this.hours() ?? undefined) : undefined,
      certificate: this.certificate().trim() || undefined,
      note: this.note().trim() || undefined,
    });
  }
}
