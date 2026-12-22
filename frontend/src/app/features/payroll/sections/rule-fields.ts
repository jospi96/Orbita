import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { ControlContainer, FormsModule, NgForm } from '@angular/forms';
import { RuleAmount } from '@core/api/generated/models';

const UNITS: Record<RuleAmount['unit'], string> = {
  EURO: ' (€)',
  PERCENT: ' (%)',
  NUMBER: '',
  MONTH: '',
  DAYS: ' (giorni)',
  YES_NO: '',
};

/** Campi numerici delle regole; testo e unità arrivano dal server. */
@Component({
  selector: 'app-rule-fields',
  imports: [FormsModule],
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @for (a of amounts(); track a.code) {
      @if (a.unit === 'YES_NO') {
        <label class="field">
          {{ a.label }}
          <select [name]="a.code" [(ngModel)]="a.amount">
            <option [ngValue]="1">Sì</option>
            <option [ngValue]="0">No</option>
          </select>
        </label>
      } @else {
        <label class="field">
          {{ a.label }}{{ units[a.unit] }}
          <input
            type="number"
            min="0"
            step="0.0001"
            required
            [name]="a.code"
            [(ngModel)]="a.amount"
          />
        </label>
      }
    }
  `,
  styles: `
    :host {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(17rem, 1fr));
      gap: 0.75rem 1rem;
      align-items: end;
    }
  `,
})
export class RuleFields {
  readonly amounts = input.required<RuleAmount[]>();
  protected readonly units = UNITS;
}

/** Valori da mandare al server, per codice. */
export function ruleValues(amounts: readonly RuleAmount[]): Record<string, number> {
  return Object.fromEntries(amounts.map((a) => [a.code, a.amount]));
}
