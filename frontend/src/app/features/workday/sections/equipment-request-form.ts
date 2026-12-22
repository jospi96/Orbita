import { ChangeDetectionStrategy, Component, computed, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { EquipmentOption, NewEquipmentRequest } from '@core/api/generated/models';
import { EQUIPMENT_URGENCY } from '@shared/util/equipment-labels';

/** Valore della tendina per una richiesta scritta a parole. */
const FREE = 'altro';

/** Campi di una richiesta: un articolo, una licenza o una descrizione. */
@Component({
  selector: 'app-equipment-request-form',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="stack" #f="ngForm" (ngSubmit)="submit()">
      <label class="field">
        Cosa ti serve
        <select name="choice" required [ngModel]="choice()" (ngModelChange)="choice.set($event)">
          <option value="" disabled>Scegli</option>
          @if (hardware().length) {
            <optgroup label="Hardware">
              @for (o of hardware(); track o.id) {
                <option [value]="o.id">{{ text(o) }}</option>
              }
            </optgroup>
          }
          @if (licenses().length) {
            <optgroup label="Licenze">
              @for (o of licenses(); track o.id) {
                <option [value]="o.id">{{ text(o) }}</option>
              }
            </optgroup>
          }
          <option [value]="free">Altro, lo descrivo</option>
        </select>
      </label>
      @if (choice() === free) {
        <div class="grid-2">
          <label class="field">
            Descrizione
            <input
              name="description"
              required
              maxlength="300"
              [ngModel]="description()"
              (ngModelChange)="description.set($event)"
            />
          </label>
          <label class="field">
            Spesa prevista in euro, se la conosci
            <input
              name="cost"
              type="number"
              min="0"
              step="0.01"
              [ngModel]="cost()"
              (ngModelChange)="cost.set($event)"
            />
          </label>
        </div>
      }
      <label class="field">
        Motivo
        <textarea
          name="motive"
          rows="3"
          required
          maxlength="1000"
          [ngModel]="motive()"
          (ngModelChange)="motive.set($event)"
        ></textarea>
      </label>
      <label class="field">
        Urgenza
        <select name="urgency" [ngModel]="urgency()" (ngModelChange)="urgency.set($event)">
          @for (u of urgencies; track u.code) {
            <option [value]="u.code">{{ u.label }}</option>
          }
        </select>
      </label>
      <div class="row">
        <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
          Manda la richiesta
        </button>
      </div>
    </form>
  `,
})
export class EquipmentRequestForm {
  readonly options = input.required<readonly EquipmentOption[]>();
  readonly busy = input(false);
  readonly sent = output<NewEquipmentRequest>();

  protected readonly free = FREE;
  protected readonly urgencies = EQUIPMENT_URGENCY;
  protected readonly choice = signal('');
  protected readonly description = signal('');
  protected readonly cost = signal<number | null>(null);
  protected readonly motive = signal('');
  protected readonly urgency = signal<NewEquipmentRequest['urgency']>('NORMAL');

  protected readonly hardware = computed(() => this.options().filter((o) => o.kind === 'HARDWARE'));
  protected readonly licenses = computed(() => this.options().filter((o) => o.kind === 'LICENSE'));

  protected text(option: EquipmentOption): string {
    return option.available ? option.name : `${option.name} (da ordinare)`;
  }

  protected submit(): void {
    const chosen = this.options().find((o) => o.id === this.choice());
    this.sent.emit({
      variantId: chosen?.kind === 'HARDWARE' ? chosen.id : undefined,
      licenseId: chosen?.kind === 'LICENSE' ? chosen.id : undefined,
      description: chosen ? undefined : this.description().trim(),
      estimatedCost: chosen ? undefined : (this.cost() ?? undefined),
      motive: this.motive().trim(),
      urgency: this.urgency(),
    });
  }
}
