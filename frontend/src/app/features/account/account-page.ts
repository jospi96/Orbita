import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { MIN_PASSWORD_LENGTH } from '@shared/util/password';

/** Dati di chi è collegato e cambio della propria password. */
@Component({
  selector: 'app-account-page',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--narrow stack">
      <div class="page-header">
        <h1>Il mio account</h1>
      </div>
      @if (session.user(); as user) {
        <dl class="card details">
          <dt>Nome</dt>
          <dd>{{ user.displayName }}</dd>
          <dt>Email</dt>
          <dd>{{ user.email }}</dd>
        </dl>
      }
      <form class="card stack" (ngSubmit)="save()">
        <h2>Cambia password</h2>
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (done()) {
          <app-alert tone="success">
            Password cambiata. Sugli altri dispositivi dovrai accedere di nuovo.
          </app-alert>
        }
        <label class="field">
          Password attuale
          <input
            type="password"
            name="current"
            required
            autocomplete="current-password"
            [(ngModel)]="current"
          />
        </label>
        <label class="field">
          Password nuova
          <input
            type="password"
            name="next"
            required
            maxlength="200"
            autocomplete="new-password"
            [(ngModel)]="next"
          />
          <small class="muted">Almeno {{ min }} caratteri.</small>
        </label>
        <label class="field">
          Ripeti la password nuova
          <input
            type="password"
            name="repeat"
            required
            maxlength="200"
            autocomplete="new-password"
            [(ngModel)]="repeat"
          />
        </label>
        <div class="row">
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="busy() || !current || next.length < min || !repeat"
          >
            Cambia password
          </button>
        </div>
      </form>
    </section>
  `,
})
export class AccountPage {
  protected readonly session = inject(AuthSession);

  protected readonly min = MIN_PASSWORD_LENGTH;
  protected current = '';
  protected next = '';
  protected repeat = '';
  protected readonly busy = signal(false);
  protected readonly done = signal(false);
  protected readonly error = signal<string | null>(null);

  protected save(): void {
    this.done.set(false);
    if (this.next !== this.repeat) {
      this.error.set('Le due password nuove non coincidono.');
      return;
    }
    this.error.set(null);
    this.busy.set(true);
    this.session.changePassword(this.current, this.next).subscribe({
      next: () => {
        this.busy.set(false);
        this.done.set(true);
        this.current = this.next = this.repeat = '';
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
