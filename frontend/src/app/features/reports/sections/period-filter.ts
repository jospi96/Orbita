import { ChangeDetectionStrategy, Component, model, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { isoDay } from '@shared/util/format';

/** Primo e ultimo giorno, compresi. */
export interface Period {
  from: string;
  to: string;
}

type Preset = '7' | '30' | '90' | 'month' | 'year' | 'custom';

/** Il periodo che finisce oggi. */
export function presetPeriod(preset: Exclude<Preset, 'custom'>, today = new Date()): Period {
  const year = today.getFullYear();
  const month = today.getMonth();
  let from: Date;
  if (preset === 'month') {
    from = new Date(year, month, 1);
  } else if (preset === 'year') {
    from = new Date(year, 0, 1);
  } else {
    from = new Date(year, month, today.getDate() - Number(preset) + 1);
  }
  return { from: isoDay(from), to: isoDay(today) };
}

/** Periodo dei report: intervalli pronti oppure due date scelte. */
@Component({
  selector: 'app-period-filter',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <label class="field"
      >Periodo
      <select [ngModel]="preset()" (ngModelChange)="choose($event)">
        <option value="7">Ultimi 7 giorni</option>
        <option value="30">Ultimi 30 giorni</option>
        <option value="90">Ultimi 90 giorni</option>
        <option value="month">Questo mese</option>
        <option value="year">Quest'anno</option>
        <option value="custom">Scegli le date</option>
      </select>
    </label>
    @if (preset() === 'custom') {
      <label class="field"
        >Dal
        <input
          type="date"
          [ngModel]="period().from"
          [max]="period().to"
          (ngModelChange)="set({ from: $event, to: period().to })"
        />
      </label>
      <label class="field"
        >Al
        <input
          type="date"
          [ngModel]="period().to"
          [min]="period().from"
          (ngModelChange)="set({ from: period().from, to: $event })"
        />
      </label>
    }
  `,
  styles: `
    :host {
      display: contents;
    }
  `,
})
export class PeriodFilter {
  readonly period = model.required<Period>();
  protected readonly preset = signal<Preset>('30');

  protected choose(preset: Preset): void {
    this.preset.set(preset);
    if (preset !== 'custom') {
      this.period.set(presetPeriod(preset));
    }
  }

  /** Una data a metà digitazione è vuota: si aspetta che sia completa. */
  protected set(period: Period): void {
    if (period.from && period.to) {
      this.period.set(period);
    }
  }
}
