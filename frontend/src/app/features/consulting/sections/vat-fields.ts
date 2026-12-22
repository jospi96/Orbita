import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { ControlContainer, FormsModule, NgForm } from '@angular/forms';
import { ServiceVatDto } from '@core/api/generated/models';
import { optional } from './labels';

/** Con un'aliquota la natura non serve; i campi vuoti diventano nulli. */
export function cleanVat(vat: ServiceVatDto): ServiceVatDto {
  return {
    rate: vat.rate,
    nature: vat.rate === 0 ? (optional(vat.nature)?.toUpperCase() ?? null) : null,
    note: vat.rate === 0 ? (optional(vat.note) ?? null) : null,
  };
}

/** Aliquota e, quando è zero, codice natura e riferimento di legge. Sta nel form di chi lo usa. */
@Component({
  selector: 'app-vat-fields',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
  template: `
    @let v = value();
    <div class="grid-2">
      <label class="field">
        {{ label() }}
        <input
          name="vatRate"
          type="number"
          min="0"
          max="99"
          step="0.01"
          required
          [(ngModel)]="v.rate"
        />
      </label>
      @if (v.rate === 0) {
        <label class="field">
          Codice natura
          <input
            name="vatNature"
            required
            pattern="[Nn][1-7](\\.[1-9])?"
            placeholder="N2.1"
            [(ngModel)]="v.nature"
          />
        </label>
        <label class="field">
          Riferimento di legge in fattura
          <input
            name="vatNote"
            maxlength="100"
            placeholder="Art. 7-ter DPR 633/72"
            [(ngModel)]="v.note"
          />
        </label>
      }
    </div>
  `,
})
export class VatFields {
  readonly value = input.required<ServiceVatDto>();
  readonly label = input.required<string>();
}
