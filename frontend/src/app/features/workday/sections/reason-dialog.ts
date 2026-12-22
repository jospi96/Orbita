import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Modal } from '@shared/ui/modal/modal';

/** Chiede il motivo di un no, facoltativo: lo legge chi ha fatto la richiesta. */
@Component({
  selector: 'app-reason-dialog',
  imports: [FormsModule, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [label]="label()" (closed)="closed.emit()">
      <form class="stack" (ngSubmit)="confirmed.emit(reason().trim())">
        <label class="field">
          Motivo
          <textarea
            name="reason"
            rows="3"
            maxlength="500"
            [ngModel]="reason()"
            (ngModelChange)="reason.set($event)"
          ></textarea>
        </label>
        <div class="row">
          <button class="btn btn--primary" type="submit">{{ action() }}</button>
        </div>
      </form>
    </app-modal>
  `,
})
export class ReasonDialog {
  readonly label = input.required<string>();
  readonly action = input.required<string>();
  readonly confirmed = output<string>();
  readonly closed = output<void>();

  protected readonly reason = signal('');
}
