import { ChangeDetectionStrategy, Component, input, model } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MIN_PASSWORD_LENGTH, generatePassword } from '@shared/util/password';

/** Password scelta per un altro utente: resta visibile, perché va comunicata a voce o per iscritto. */
@Component({
  selector: 'app-password-input',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <label class="field">
      {{ label() }}
      <span class="line">
        <input
          type="text"
          name="new-password"
          autocomplete="off"
          spellcheck="false"
          maxlength="200"
          [(ngModel)]="value"
          [ngModelOptions]="{ standalone: true }"
        />
        <button class="btn btn--ghost" type="button" (click)="generate()">Genera</button>
      </span>
      <small class="muted">Almeno {{ min }} caratteri.</small>
    </label>
  `,
  styles: `
    .line {
      display: flex;
      gap: 0.5rem;
    }
    input {
      flex: 1;
      min-width: 0;
    }
  `,
})
export class PasswordInput {
  readonly label = input('Password');
  readonly value = model('');

  protected readonly min = MIN_PASSWORD_LENGTH;

  protected generate(): void {
    this.value.set(generatePassword());
  }
}
