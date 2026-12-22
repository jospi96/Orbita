import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TimesheetResponse, WorkDay } from '@core/api/generated/models';
import {
  Cells,
  canWrite,
  cellKey,
  dayTotal,
  expectedOn,
  shownWorks,
  workTotal,
  writeCell,
} from './hours';
import { formatHours, leaveLabel } from './labels';

/** Mese di ore: un giorno per riga, un lavoro per colonna. */
@Component({
  selector: 'app-hours-grid',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="scroll">
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Giorno</th>
            @for (w of works(); track w.id) {
              <th scope="col" class="work">
                {{ w.name }}
                <small>{{
                  w.project ? w.clientName + ', ' + w.project : 'Attività interna'
                }}</small>
              </th>
            }
            <th scope="col" class="num">Totale</th>
          </tr>
        </thead>
        <tbody>
          @for (d of sheet().days; track d.day) {
            <tr [class.off]="expected(d) === 0">
              <th scope="row">
                {{ dayName(d.day) }}
                @if (note(d); as text) {
                  <small>{{ text }}</small>
                }
              </th>
              @for (w of works(); track w.id) {
                <td class="work">
                  @if (readonly()) {
                    {{ value(d.day, w.id) ? hours(value(d.day, w.id)!) : '' }}
                  } @else {
                    <input
                      type="number"
                      inputmode="decimal"
                      min="0"
                      max="24"
                      step="0.5"
                      [attr.aria-label]="w.name + ', ' + dayName(d.day)"
                      [disabled]="!canWrite(w, d.day) && !value(d.day, w.id)"
                      [ngModel]="value(d.day, w.id)"
                      (ngModelChange)="write(d.day, w.id, $event)"
                    />
                  }
                </td>
              }
              <td class="num" [class.short]="total(d.day) < expected(d)">
                {{ total(d.day) || expected(d) ? hours(total(d.day)) : '' }}
                @if (expected(d)) {
                  <span class="muted">/ {{ hours(expected(d)) }}</span>
                }
              </td>
            </tr>
          }
        </tbody>
        <tfoot>
          <tr>
            <th scope="row">Totale</th>
            @for (w of works(); track w.id) {
              <td class="work">
                <strong>{{ hours(ofWork(w.id)) }}</strong>
              </td>
            }
            <td class="num">
              <strong>{{ hours(sum()) }}</strong>&ngsp;
              <span class="muted">/ {{ hours(sheet().expectedHours) }}</span>
            </td>
          </tr>
        </tfoot>
      </table>
    </div>
  `,
  styles: `
    :host {
      display: block;
    }
    .scroll {
      overflow-x: auto;
    }
    .table th,
    .table td {
      padding-block: 0.3rem;
    }
    small {
      display: block;
      font-weight: 400;
      color: var(--color-muted);
    }
    tbody th,
    tfoot th {
      white-space: nowrap;
      font-size: inherit;
      color: inherit;
    }
    .work {
      min-width: 7rem;
      max-width: 14rem;
    }
    .work input {
      max-width: 6rem;
      min-height: 2.25rem;
    }
    .off {
      background: color-mix(in srgb, var(--color-text) 4%, transparent);
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
    .short {
      color: var(--color-warning);
    }
    tfoot td,
    tfoot th {
      border-top: 1px solid var(--color-border-strong);
      border-bottom: 0;
    }
  `,
})
export class HoursGrid {
  readonly sheet = input.required<TimesheetResponse>();
  readonly cells = model.required<Cells>();
  readonly readonly = input(false);
  /** Attività interne da mostrare anche senza ore. */
  readonly added = input<readonly string[]>([]);

  protected readonly hours = formatHours;
  protected readonly expected = expectedOn;
  protected readonly canWrite = canWrite;
  protected readonly works = computed(() =>
    shownWorks(this.sheet().works, this.cells(), this.added()).filter(
      (w) => !this.readonly() || workTotal(this.cells(), w.id) > 0,
    ),
  );
  protected readonly sum = computed(() =>
    Object.values(this.cells()).reduce((sum, hours) => sum + hours, 0),
  );

  protected value(day: string, workId: string): number | null {
    return this.cells()[cellKey(day, workId)] ?? null;
  }

  protected write(day: string, workId: string, hours: number | null): void {
    this.cells.set(writeCell(this.cells(), cellKey(day, workId), hours));
  }

  protected total(day: string): number {
    return dayTotal(this.cells(), day);
  }

  protected ofWork(workId: string): number {
    return workTotal(this.cells(), workId);
  }

  /** "lun 1". */
  protected dayName(day: string): string {
    return new Intl.DateTimeFormat('it', { weekday: 'short', day: 'numeric' }).format(
      new Date(`${day}T00:00:00`),
    );
  }

  protected note(day: WorkDay): string | null {
    if (day.holiday) {
      return day.holiday;
    }
    return day.absence ? `${leaveLabel(day.absence)}, ${formatHours(day.absenceHours)} h` : null;
  }
}
