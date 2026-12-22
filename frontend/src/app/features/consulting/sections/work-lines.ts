import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ConsultantOption } from '@core/api/generated/models';
import { formatMoney } from '@shared/util/format';
import { UNITS } from './labels';
import { WorkLine, emptyLine, lineTotal, linesTotal, usedLabel } from './work-line';

/** Righe di un'offerta o di una commessa: chi lavora, a che tariffa e per quanto. */
@Component({
  selector: 'app-work-lines',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="scroll">
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Persona</th>
            <th scope="col">Attività</th>
            <th scope="col">Si paga a</th>
            <th scope="col">Tariffa (€)</th>
            <th scope="col">{{ dates() ? 'Budget' : 'Quantità' }}</th>
            @if (dates()) {
              <th scope="col" class="num">Usato</th>
              <th scope="col">Dal</th>
              <th scope="col">Al</th>
              <th scope="col">Impegno (%)</th>
            }
            <th scope="col" class="num">Totale</th>
            <th scope="col"><span class="visually-hidden">Azioni</span></th>
          </tr>
        </thead>
        <tbody>
          @for (line of lines(); track $index; let i = $index) {
            <tr>
              <td>
                <select
                  aria-label="Persona"
                  [disabled]="disabled()"
                  [ngModel]="line.employeeId"
                  (ngModelChange)="choosePerson(i, $event)"
                >
                  <option [ngValue]="undefined">Nessuna</option>
                  @for (c of options(line.employeeId); track c.id) {
                    <option [ngValue]="c.id">{{ c.name }}</option>
                  }
                </select>
              </td>
              <td class="wide">
                <input
                  aria-label="Attività"
                  maxlength="300"
                  [disabled]="disabled()"
                  [ngModel]="line.description"
                  (ngModelChange)="patch(i, { description: $event })"
                />
              </td>
              <td>
                <select
                  aria-label="Si paga a"
                  [disabled]="disabled()"
                  [ngModel]="line.unit"
                  (ngModelChange)="chooseUnit(i, $event)"
                >
                  @for (u of units; track u.code) {
                    <option [value]="u.code">{{ u.label }}</option>
                  }
                </select>
              </td>
              <td class="amount">
                <input
                  aria-label="Tariffa"
                  type="number"
                  min="0"
                  step="0.01"
                  [disabled]="disabled()"
                  [ngModel]="line.rate"
                  (ngModelChange)="patch(i, { rate: $event })"
                />
              </td>
              <td class="amount">
                <input
                  [attr.aria-label]="dates() ? 'Budget' : 'Quantità'"
                  type="number"
                  min="0"
                  step="0.5"
                  [disabled]="disabled()"
                  [ngModel]="line.quantity"
                  (ngModelChange)="patch(i, { quantity: $event })"
                />
              </td>
              @if (dates()) {
                <td class="num" [class.over]="(line.used ?? 0) > (line.quantity ?? 0)">
                  {{ usedLabel(line) }}
                </td>
                <td>
                  <input
                    aria-label="Dal"
                    type="date"
                    [disabled]="disabled()"
                    [ngModel]="line.startsOn"
                    (ngModelChange)="patch(i, { startsOn: $event })"
                  />
                </td>
                <td>
                  <input
                    aria-label="Al"
                    type="date"
                    [disabled]="disabled()"
                    [ngModel]="line.endsOn"
                    (ngModelChange)="patch(i, { endsOn: $event })"
                  />
                </td>
                <td class="amount">
                  <input
                    aria-label="Impegno in percentuale"
                    type="number"
                    min="1"
                    max="100"
                    step="1"
                    [disabled]="disabled()"
                    [ngModel]="line.allocationPercent"
                    (ngModelChange)="patch(i, { allocationPercent: $event })"
                  />
                </td>
              }
              <td class="num">{{ money(total(line)) }}</td>
              <td class="actions">
                @if (!disabled()) {
                  <button
                    class="btn btn--small btn--danger"
                    type="button"
                    [attr.aria-label]="'Togli la riga ' + (i + 1)"
                    (click)="remove(i)"
                  >
                    Togli
                  </button>
                }
              </td>
            </tr>
          } @empty {
            <tr>
              <td [attr.colspan]="dates() ? 11 : 7" class="muted">Nessuna riga ancora.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
    <div class="foot">
      @if (!disabled()) {
        <button class="btn" type="button" (click)="add()">Aggiungi una riga</button>
      }
      <strong class="sum">Totale, IVA esclusa: {{ money(sum()) }}</strong>
    </div>
  `,
  styles: `
    :host {
      display: block;
    }
    .scroll {
      overflow-x: auto;
    }
    td {
      min-width: 9.5rem;
    }
    td:first-child {
      min-width: 12rem;
    }
    td.wide {
      min-width: 14rem;
      width: 40%;
    }
    td.amount {
      min-width: 7rem;
    }
    td.num,
    td.actions {
      min-width: 0;
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
    .over {
      color: var(--color-danger);
    }
    .foot {
      display: flex;
      flex-wrap: wrap;
      gap: 1rem;
      align-items: center;
      margin-top: 1rem;
    }
    .sum {
      margin-left: auto;
    }
  `,
})
export class WorkLines {
  readonly lines = model.required<WorkLine[]>();
  readonly consultants = input.required<ConsultantOption[]>();
  /** Vero per le commesse, dove ogni riga ha il suo periodo. */
  readonly dates = input(false);
  readonly disabled = input(false);

  protected readonly units = UNITS;
  protected readonly money = formatMoney;
  protected readonly total = lineTotal;
  protected readonly usedLabel = usedLabel;
  protected readonly sum = computed(() => linesTotal(this.lines()));

  /** Chi non lavora più si vede solo dove è già scelto. */
  protected options(selected?: string): ConsultantOption[] {
    return this.consultants().filter((c) => c.active || c.id === selected);
  }

  protected add(): void {
    this.lines.update((lines) => [...lines, emptyLine()]);
  }

  protected remove(index: number): void {
    this.lines.update((lines) => lines.filter((_, i) => i !== index));
  }

  protected patch(index: number, change: Partial<WorkLine>): void {
    this.lines.update((lines) =>
      lines.map((line, i) => (i === index ? { ...line, ...change } : line)),
    );
  }

  /** Propone il ruolo della persona come attività, se non se n'è scritta una. */
  protected choosePerson(index: number, employeeId: string | undefined): void {
    const job = this.consultants().find((c) => c.id === employeeId)?.jobTitle ?? '';
    const description = this.lines()[index].description || job;
    this.patch(index, { employeeId, description });
  }

  protected chooseUnit(index: number, unit: WorkLine['unit']): void {
    const quantity = this.lines()[index].quantity ?? (unit === 'FIXED' ? 1 : null);
    this.patch(index, { unit, quantity });
  }
}
