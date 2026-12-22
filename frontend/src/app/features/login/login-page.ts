import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthSession } from '@core/auth/auth-session';
import { TenantStore } from '@core/tenant/tenant.store';
import { homePath } from '@core/auth/home-path';
import { problemCode, problemMessage } from '@core/errors/problem-message';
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
      <form (ngSubmit)="submit()" #f="ngForm">
        <label>
          Email
          <input type="email" name="email" [(ngModel)]="email" required autocomplete="username" />
        </label>
        <label>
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
      max-width: 22rem;
      margin: 3rem auto;
    }
    form {
      display: grid;
      gap: 1rem;
    }
    label {
      display: grid;
      gap: 0.25rem;
      font-weight: 500;
    }
  `,
})
export class LoginPage {
  private readonly session = inject(AuthSession);
  private readonly router = inject(Router);
  private readonly tenant = inject(TenantStore);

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
        next: () =>
          void this.router.navigateByUrl(
            this.redirect() || homePath(this.session, !!this.tenant.tenantId()),
          ),
        error: (e: unknown) =>
          this.error.set(
            problemCode(e) === INVALID_CREDENTIALS
              ? 'Email o password non corretti'
              : problemMessage(e),
          ),
      });
  }
}
