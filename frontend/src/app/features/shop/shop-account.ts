import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AccountOrderResponse } from '@core/api/generated/models';
import { NegozioOnlineAccountService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { homePath } from '@core/auth/home-path';
import { problemCode, problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ORDER_STATUS_LABELS } from '@shared/util/order-status';
import { Observable, catchError, map, throwError } from 'rxjs';
import { GoogleButton } from './google-button';
import { ShopAccountState } from './shop-account.state';
import { ShopState } from './shop.state';

const LOGIN_FAILED = 'SHOP_ACCOUNT_LOGIN_FAILED';

type Mode = 'login' | 'register' | 'forgot';

/** Area del cliente: accesso, registrazione, ordini e dati personali. */
@Component({
  selector: 'app-shop-account',
  imports: [FormsModule, RouterLink, Alert, GoogleButton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (state.account(); as a) {
      <div class="page-header">
        <h1>Ciao {{ a.firstName }}</h1>
        <button class="btn btn--ghost" type="button" (click)="state.logout()">Esci</button>
      </div>
      @if (!a.emailVerified) {
        <div class="card stack">
          <p>
            Conferma la tua email con il link che ti abbiamo mandato a {{ a.email }}: così vedi
            anche gli ordini fatti prima senza account.
          </p>
          @if (sent()) {
            <p role="status">Email inviata.</p>
          } @else {
            <button class="btn btn--small" type="button" (click)="resend()">Manda di nuovo</button>
          }
        </div>
      }
      <div class="card stack">
        <h2>I tuoi ordini</h2>
        @for (o of orders(); track o.token) {
          <a class="order" [routerLink]="[shop.base, 'order', o.token]">
            <span
              ><strong>{{ o.number }}</strong> · {{ date(o.placedAt) }}</span
            >
            <span>{{ o.statusName ?? label(o.status) }}</span>
            <span>{{ shop.format({ amount: o.total, currency: o.currency }) }}</span>
          </a>
        } @empty {
          <p>Non hai ancora fatto ordini.</p>
        }
      </div>
      <form class="card stack" (ngSubmit)="saveProfile()">
        <h2>I tuoi dati</h2>
        <p class="muted">{{ a.email }}</p>
        <label class="field"
          >Nome <input name="firstName" required maxlength="100" [(ngModel)]="firstName"
        /></label>
        <label class="field"
          >Cognome <input name="lastName" required maxlength="100" [(ngModel)]="lastName"
        /></label>
        <label class="field"
          >Telefono <input name="phone" type="tel" maxlength="50" [(ngModel)]="phone"
        /></label>
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
          @if (saved()) {
            <span role="status">Salvato.</span>
          }
        </div>
      </form>
    } @else if (shop.storefront()?.accountsEnabled) {
      <div class="card stack box">
        <h1>
          {{
            mode() === 'login'
              ? 'Accedi'
              : mode() === 'register'
                ? 'Crea un account'
                : 'Nuova password'
          }}
        </h1>
        @if (shop.storefront()?.googleClientId; as clientId) {
          @if (mode() !== 'forgot') {
            <app-google-button [clientId]="clientId" (credential)="google($event)" />
          }
        }
        @if (mode() === 'forgot' && sent()) {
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
                >Nome <input name="firstName" required maxlength="100" [(ngModel)]="firstName"
              /></label>
              <label class="field"
                >Cognome <input name="lastName" required maxlength="100" [(ngModel)]="lastName"
              /></label>
            }
            @if (mode() !== 'forgot') {
              <label class="field"
                >Password {{ mode() === 'register' ? '(almeno 10 caratteri)' : '' }}
                <input
                  name="password"
                  type="password"
                  required
                  [attr.autocomplete]="mode() === 'login' ? 'current-password' : 'new-password'"
                  [minlength]="mode() === 'register' ? 10 : 1"
                  maxlength="72"
                  [(ngModel)]="password"
              /></label>
            }
            <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
              {{
                mode() === 'login'
                  ? 'Accedi'
                  : mode() === 'register'
                    ? 'Crea account'
                    : 'Mandami il link'
              }}
            </button>
          </form>
        }
        <div class="switch">
          @if (mode() !== 'login') {
            <button class="link" type="button" (click)="show('login')">Ho già un account</button>
          }
          @if (mode() !== 'register') {
            <button class="link" type="button" (click)="show('register')">Crea un account</button>
          }
          @if (mode() === 'login') {
            <button class="link" type="button" (click)="show('forgot')">
              Password dimenticata
            </button>
          }
        </div>
      </div>
    } @else if (shop.storefront()) {
      <p>Questo negozio non usa gli account: segui il tuo ordine con il link ricevuto.</p>
    }
  `,
  styles: `
    .box {
      max-width: 26rem;
      margin: 0 auto;
    }
    .card {
      margin-bottom: 1rem;
    }
    .order {
      display: flex;
      justify-content: space-between;
      gap: 1rem;
      flex-wrap: wrap;
      padding: 0.6rem 0;
      color: inherit;
      text-decoration: none;
      border-bottom: 1px solid color-mix(in srgb, var(--color-text) 15%, transparent);
    }
    .switch {
      display: flex;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .link {
      background: none;
      border: 0;
      padding: 0;
      color: var(--color-primary);
      text-decoration: underline;
      cursor: pointer;
      font: inherit;
    }
  `,
})
export class ShopAccountPage {
  protected readonly shop = inject(ShopState);
  protected readonly state = inject(ShopAccountState);
  private readonly api = inject(NegozioOnlineAccountService);
  private readonly staff = inject(AuthSession);
  private readonly router = inject(Router);

  protected readonly mode = signal<Mode>('login');
  protected readonly orders = signal<AccountOrderResponse[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly sent = signal(false);
  protected readonly saved = signal(false);
  protected email = '';
  protected password = '';
  protected firstName = '';
  protected lastName = '';
  protected phone = '';

  constructor() {
    effect(() => {
      const account = this.state.account();
      untracked(() => {
        this.orders.set([]);
        if (account) {
          this.firstName = account.firstName;
          this.lastName = account.lastName;
          this.phone = account.phone ?? '';
          this.loadOrders();
        }
      });
    });
  }

  protected show(mode: Mode): void {
    this.mode.set(mode);
    this.error.set(null);
    this.sent.set(false);
  }

  protected submit(): void {
    if (this.mode() === 'forgot') {
      this.run(this.api.shopAccountRequestPasswordReset({ body: { email: this.email } }), () =>
        this.sent.set(true),
      );
    } else if (this.mode() === 'login') {
      this.run(this.login(), () => (this.password = ''));
    } else {
      const { email, password, firstName, lastName } = this;
      this.run(
        this.state.register({ email, password, firstName, lastName }),
        () => (this.password = ''),
      );
    }
  }

  protected google(credential: string): void {
    this.run(this.state.google(credential));
  }

  protected resend(): void {
    this.run(this.api.shopAccountSendVerification(this.state.header()), () => this.sent.set(true));
  }

  protected saveProfile(): void {
    this.saved.set(false);
    this.run(
      this.api.shopAccountUpdate({
        ...this.state.header(),
        body: {
          firstName: this.firstName,
          lastName: this.lastName,
          phone: this.phone || undefined,
        },
      }),
      (account) => {
        this.state.account.set(account);
        this.saved.set(true);
      },
    );
  }

  protected label(status: AccountOrderResponse['status']): string {
    return ORDER_STATUS_LABELS[status];
  }

  protected date(iso: string): string {
    return new Intl.DateTimeFormat(this.shop.language() ?? 'it', { dateStyle: 'medium' }).format(
      new Date(iso),
    );
  }

  /**
   * Entra come cliente. Se le credenziali non sono di un cliente ma dello staff si apre il gestionale:
   * i due tipi di account sono separati, ma chi scrive dati giusti deve entrare da qualsiasi pagina.
   */
  private login(): Observable<void> {
    const { email, password } = this;
    return this.state.login(email, password).pipe(
      map(() => undefined),
      catchError((error: unknown) =>
        problemCode(error) === LOGIN_FAILED
          ? this.staff.login(email, password).pipe(
              map(() => void this.router.navigateByUrl(homePath(this.staff))),
              // Nemmeno dello staff: vale la risposta del negozio.
              catchError(() => throwError(() => error)),
            )
          : throwError(() => error),
      ),
    );
  }

  private loadOrders(): void {
    this.api.shopAccountOrders(this.state.header()).subscribe({
      next: (orders) => this.orders.set(orders),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private run<T>(request: Observable<T>, done?: (result: T) => void): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (result) => {
        this.busy.set(false);
        done?.(result);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
