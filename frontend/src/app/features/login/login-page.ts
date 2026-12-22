import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthSession } from '@core/auth/auth-session';
import { homePath } from '@core/auth/home-path';
import { problemCode, problemMessage } from '@core/errors/problem-message';
import { ThemeService } from '@core/theme/theme.service';
import { Alert } from '@shared/ui/alert/alert';

const INVALID_CREDENTIALS = 'IDENTITY_INVALID_CREDENTIALS';

/** Accesso dello staff con email e password. */
@Component({
  selector: 'app-login-page',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card login">
      <h1>Accedi</h1>
      <p class="muted">Area riservata allo staff di {{ theme.brandName() }}.</p>
      <form (ngSubmit)="submit()" #f="ngForm">
        <label class="field">
          Email
          <input type="email" name="email" [(ngModel)]="email" required autocomplete="username" />
        </label>
        <label class="field">
          Password
          <input
            type="password"
            name="password"
            [(ngModel)]="password"
            required
            autocomplete="current-password"
          />
        </label>
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        <button type="submit" class="btn btn--primary" [disabled]="f.invalid || submitting()">
          Accedi
        </button>
      </form>
    </section>
  `,
  styles: `
    .login {
      max-width: 24rem;
      margin: clamp(1rem, 10vh, 6rem) auto 0;
      padding: 2rem;
    }
    h1 {
      margin-bottom: 0.25rem;
    }
    .muted {
      margin: 0 0 1.5rem;
    }
    form {
      display: grid;
      gap: 1.1rem;
    }
    .btn {
      margin-top: 0.4rem;
    }
  `,
})
export class LoginPage {
  private readonly session = inject(AuthSession);
  private readonly router = inject(Router);
  protected readonly theme = inject(ThemeService);

  /** Pagina da riaprire dopo l'accesso (query param). */
  readonly redirect = input<string>();

  protected email = '';
  protected password = '';
  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);

  protected submit(): void {
    if (this.submitting()) {
      return;
    }
    this.error.set(null);
    this.submitting.set(true);
    this.session
      .login(this.email, this.password)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => void this.router.navigateByUrl(this.redirect() || homePath(this.session)),
        error: (e: unknown) =>
          this.error.set(
            problemCode(e) === INVALID_CREDENTIALS
              ? 'Email o password non corretti'
              : problemMessage(e),
          ),
      });
  }
}
