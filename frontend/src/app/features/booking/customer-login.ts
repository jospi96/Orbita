import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Observable, catchError, map, throwError } from 'rxjs';
import { AreaClienteAccountService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { homePath } from '@core/auth/home-path';
import { problemCode, problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { CustomerAccountState } from './customer-account.state';

const LOGIN_FAILED = 'SHOP_ACCOUNT_LOGIN_FAILED';

type Mode = 'login' | 'register' | 'forgot';

const TITLES: Record<Mode, string> = {
  login: 'Accedi',
  register: 'Crea un account',
  forgot: 'Nuova password',
};
const ACTIONS: Record<Mode, string> = {
  login: 'Accedi',
  register: 'Crea account',
  forgot: 'Mandami il link',
};

/** Accesso, registrazione e password dimenticata del cliente del salone. */
@Component({
  selector: 'app-customer-login',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack box">
      <h1>{{ titles[mode()] }}</h1>
      @if (mode() !== 'forgot') {
        <p class="muted">
          Vedi e disdici i tuoi appuntamenti, segui gli ordini e chiedi assistenza.
        </p>
      }
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (sent()) {
        <p role="status">
          Se c'è un account con questa email, ti abbiamo mandato il link per scegliere una nuova
          password.
        </p>
      } @else {
        <form class="stack" (ngSubmit)="submit()" #f="ngForm">
          <label class="field"
            >Email
            <input name="email" type="email" autocomplete="email" required [(ngModel)]="email"
          /></label>
          @if (mode() === 'register') {
            <label class="field"
              >Nome
              <input
                name="firstName"
                autocomplete="given-name"
                required
                maxlength="100"
                [(ngModel)]="firstName"
            /></label>
            <label class="field"
              >Cognome
              <input
                name="lastName"
                autocomplete="family-name"
                required
                maxlength="100"
                [(ngModel)]="lastName"
            /></label>
            <label class="field"
              >Telefono (facoltativo)
              <input name="phone" type="tel" autocomplete="tel" maxlength="50" [(ngModel)]="phone"
            /></label>
          }
          @if (mode() !== 'forgot') {
            <label class="field"
              >Password
              <input
                name="password"
                type="password"
                required
                maxlength="72"
                [minlength]="mode() === 'register' ? 10 : 1"
                [attr.autocomplete]="mode() === 'login' ? 'current-password' : 'new-password'"
                [(ngModel)]="password"
              />
              @if (mode() === 'register') {
                <small>Almeno 10 caratteri.</small>
              }
            </label>
          }
          <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
            {{ actions[mode()] }}
          </button>
        </form>
      }
      <div class="row">
        @if (mode() !== 'login') {
          <button class="btn btn--small btn--ghost" type="button" (click)="show('login')">
            Ho già un account
          </button>
        }
        @if (mode() !== 'register') {
          <button class="btn btn--small btn--ghost" type="button" (click)="show('register')">
            Crea un account
          </button>
        }
        @if (mode() === 'login') {
          <button class="btn btn--small btn--ghost" type="button" (click)="show('forgot')">
            Password dimenticata
          </button>
        }
      </div>
    </div>
  `,
  styles: `
    .box {
      max-width: 26rem;
      margin: 0 auto;
    }
    h1 {
      margin: 0;
    }
  `,
})
export class CustomerLogin {
  private readonly state = inject(CustomerAccountState);
  private readonly api = inject(AreaClienteAccountService);
  private readonly staff = inject(AuthSession);
  private readonly router = inject(Router);

  protected readonly titles = TITLES;
  protected readonly actions = ACTIONS;
  protected readonly mode = signal<Mode>('login');
  protected readonly busy = signal(false);
  protected readonly sent = signal(false);
  protected readonly error = signal<string | null>(null);
  protected email = '';
  protected password = '';
  protected firstName = '';
  protected lastName = '';
  protected phone = '';

  protected show(mode: Mode): void {
    this.mode.set(mode);
    this.error.set(null);
    this.sent.set(false);
  }

  protected submit(): void {
    const { email, password, firstName, lastName } = this;
    switch (this.mode()) {
      case 'login':
        this.run(this.login());
        break;
      case 'register':
        this.run(
          this.state.register({
            email,
            password,
            firstName,
            lastName,
            phone: this.phone || undefined,
          }),
        );
        break;
      case 'forgot':
        this.run(this.api.customerAreaAccountRequestPasswordReset({ body: { email } }), () =>
          this.sent.set(true),
        );
    }
  }

  /** Come nel negozio: con le credenziali dello staff si apre il gestionale. */
  private login(): Observable<unknown> {
    const { email, password } = this;
    return this.state.login(email, password).pipe(
      catchError((error: unknown) =>
        problemCode(error) === LOGIN_FAILED
          ? this.staff.login(email, password).pipe(
              map(() => void this.router.navigateByUrl(homePath(this.staff))),
              catchError(() => throwError(() => error)),
            )
          : throwError(() => error),
      ),
    );
  }

  private run(request: Observable<unknown>, done?: () => void): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        done?.();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
