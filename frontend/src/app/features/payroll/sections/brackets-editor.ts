import { ChangeDetectionStrategy, Component, input, model } from '@angular/core';
import { ControlContainer, FormsModule, NgForm } from '@angular/forms';
import { BracketDto } from '@core/api/generated/models';

/** Scaglioni di reddito con la loro percentuale. Fa parte del modulo che lo contiene. */
@Component({
  selector: 'app-brackets-editor',
  imports: [FormsModule],
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <fieldset>
      <legend>{{ label() }}</legend>
      @for (b of brackets(); track $index; let i = $index, last = $last) {
        <div class="line">
          <label class="field">
            Fino a (€)
            <input
              type="number"
              min="0.01"
              step="0.01"
              [name]="name() + 'To' + i"
              [required]="!last || !openEnded()"
              [placeholder]="last && openEnded() ? 'Senza limite' : ''"
              [ngModel]="b.upTo"
              (ngModelChange)="patch(i, { upTo: $event ?? null })"
            />
          </label>
          <label class="field">
            Percentuale
            <input
              type="number"
              min="0"
              max="100"
              step="0.001"
              required
              [name]="name() + 'Percent' + i"
              [ngModel]="b.percent"
              (ngModelChange)="patch(i, { percent: $event })"
            />
          </label>
          <button class="btn btn--ghost btn--small" type="button" (click)="remove(i)">Togli</button>
        </div>
      }
      <button class="btn btn--small" type="button" (click)="add()">Aggiungi uno scaglione</button>
    </fieldset>
  `,
  styles: `
    fieldset {
      margin: 0;
      padding: 0.75rem 1rem 1rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
    }
    legend {
      padding: 0 0.35rem;
      font-weight: 600;
    }
    .line {
      display: grid;
      grid-template-columns: 1fr 1fr auto;
      gap: 0.75rem;
      align-items: end;
      margin-bottom: 0.75rem;
    }
  `,
})
export class BracketsEditor {
  readonly label = input.required<string>();
  /** Distingue i campi quando nel modulo ci sono piu' tabelle. */
  readonly name = input.required<string>();
  /** Vero se l'ultimo scaglione non ha limite. */
  readonly openEnded = input(true);
  readonly brackets = model.required<BracketDto[]>();

  protected patch(index: number, change: Partial<BracketDto>): void {
    this.brackets.update((list) => list.map((b, i) => (i === index ? { ...b, ...change } : b)));
  }

  protected add(): void {
    this.brackets.update((list) => [...list, { upTo: null, percent: 0 }]);
  }

  protected remove(index: number): void {
    this.brackets.update((list) => list.filter((_, i) => i !== index));
  }
}
