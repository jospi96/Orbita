import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MemberResponse } from '@core/api/generated/models';
import { UtentiDelSaloneService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { PasswordInput } from '@shared/components/password-input/password-input';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { MIN_PASSWORD_LENGTH } from '@shared/util/password';

/** Password nuova per un utente dell'azienda. */
@Component({
  selector: 'app-member-password',
  imports: [FormsModule, Alert, Modal, PasswordInput],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [label]="'Password di ' + member().displayName" (closed)="closed.emit()">
      <form class="stack" (ngSubmit)="save()">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        <app-password-input label="Password nuova" [(value)]="password" />
        <p class="muted">
          L’utente dovrà accedere di nuovo con questa password e potrà cambiarla da Il mio account.
        </p>
        <div class="row">
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="busy() || password().length < min"
          >
            Cambia password
          </button>
        </div>
      </form>
    </app-modal>
  `,
})
export class MemberPassword {
  private readonly api = inject(UtentiDelSaloneService);

  readonly member = input.required<MemberResponse>();
  readonly saved = output<void>();
  readonly closed = output<void>();

  protected readonly min = MIN_PASSWORD_LENGTH;
  protected readonly password = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected save(): void {
    this.busy.set(true);
    this.error.set(null);
    const body = { password: this.password() };
    this.api.userSetPassword({ userId: this.member().userId, body }).subscribe({
      next: () => this.saved.emit(),
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
