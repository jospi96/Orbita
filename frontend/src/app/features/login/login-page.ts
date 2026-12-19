import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthSession } from '../../core/auth/auth-session';

/** Accesso dello staff con email e password. */
@Component({
  selector: 'app-login-page',
  imports: [FormsModule],
  template: `
    <section class="login">
      <h1>Accedi</h1>
      <form (ngSubmit)="submit()" #f="ngForm">
        <label>
          Email
          <input type="email" name="email" [(ngModel)]="email" required autocomplete="username" />
        </label>
        <label>
          Password
          <input type="password" name="password" [(ngModel)]="password" required autocomplete="current-password" />
        </label>
        @if (error()) {
          <p class="error" role="alert">{{ error() }}</p>
        }
        <button type="submit" [disabled]="f.invalid || submitting()">Accedi</button>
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
    }
    .error {
      color: #b00020;
    }
  `,
})
export class LoginPage {
  private readonly session = inject(AuthSession);
  private readonly router = inject(Router);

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
        next: () => void this.router.navigateByUrl(this.redirect() || '/agenda'),
        error: (e: HttpErrorResponse) =>
          this.error.set(e.status === 401 ? 'Email o password non corretti' : (e.error?.detail ?? e.message)),
      });
  }
}
