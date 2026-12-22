import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AccountOrderResponse } from '@core/api/generated/models';
import { NegozioOnlineAccountService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { homePath } from '@core/auth/home-path';
import { problemCode } from '@core/errors/problem-message';
import {
  CustomerSupport,
  SupportSubject,
} from '@shared/components/customer-support/customer-support';
import { Alert } from '@shared/ui/alert/alert';
import { ORDER_STATUS_LABELS } from '@shared/util/order-status';
import { Observable, catchError, map, throwError } from 'rxjs';
import { GoogleButton } from './google-button';
import { ShopAccountState } from './shop-account.state';
import { ShopText } from './shop-texts';
import { ShopState } from './shop.state';

const LOGIN_FAILED = 'SHOP_ACCOUNT_LOGIN_FAILED';

type Mode = 'login' | 'register' | 'forgot';

/** Area del cliente: accesso, registrazione, ordini e dati personali. */
@Component({
  selector: 'app-shop-account',
  imports: [FormsModule, RouterLink, Alert, CustomerSupport, GoogleButton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (state.account(); as a) {
      <div class="page-header">
        <h1>{{ shop.t('Ciao {0}', a.firstName) }}</h1>
        <button class="btn btn--ghost" type="button" (click)="state.logout()">
          {{ shop.t('Esci') }}
        </button>
      </div>
      @if (!a.emailVerified) {
        <div class="card stack">
          <p>
            {{
              shop.t(
                'Conferma la tua email con il link che ti abbiamo mandato a {0}: così vedi anche gli ordini fatti prima senza account.',
                a.email
              )
            }}
          </p>
          @if (sent()) {
            <p role="status">{{ shop.t('Email inviata.') }}</p>
          } @else {
            <button class="btn btn--small" type="button" (click)="resend()">
              {{ shop.t('Manda di nuovo') }}
            </button>
          }
        </div>
      }
      <div class="card stack">
        <h2>{{ shop.t('I tuoi ordini') }}</h2>
        @for (o of orders(); track o.token) {
          <a class="order" [routerLink]="[shop.base, 'order', o.token]">
            <span
              ><strong>{{ o.number }}</strong> · {{ date(o.placedAt) }}</span
            >
            <span>{{ o.statusName ?? label(o.status) }}</span>
            <span>{{ shop.format({ amount: o.total, currency: o.currency }) }}</span>
            @if (o.cancellableUntil) {
              <span class="muted hint">{{
                shop.t('Puoi annullarlo fino al {0}', shop.moment(o.cancellableUntil))
              }}</span>
            } @else if (o.returnable) {
              <span class="muted hint">{{
                o.returnUntil
                  ? shop.t('Puoi renderlo fino al {0}', date(o.returnUntil))
                  : shop.t('Puoi chiedere il reso')
              }}</span>
            }
          </a>
        }
        @if (orders()?.length === 0) {
          <p>{{ shop.t('Non hai ancora fatto ordini.') }}</p>
        }
      </div>
      @if (state.token(); as session) {
        @if (shop.storefront() && orders()) {
          <app-customer-support
            [session]="session"
            [subjects]="subjects()"
            [selected]="order()"
            [language]="shop.language() ?? 'it'"
            [translate]="translate"
            [problem]="problem"
          />
        }
      }
      <form class="card stack" (ngSubmit)="saveProfile()">
        <h2>{{ shop.t('I tuoi dati') }}</h2>
        <p class="muted">{{ a.email }}</p>
        <label class="field"
          >{{ shop.t('Nome') }}
          <input name="firstName" required maxlength="100" [(ngModel)]="firstName"
        /></label>
        <label class="field"
          >{{ shop.t('Cognome') }}
          <input name="lastName" required maxlength="100" [(ngModel)]="lastName"
        /></label>
        <label class="field"
          >{{ shop.t('Telefono') }}
          <input name="phone" type="tel" maxlength="50" [(ngModel)]="phone"
        /></label>
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">
            {{ shop.t('Salva') }}
          </button>
          @if (saved()) {
            <span role="status">{{ shop.t('Salvato.') }}</span>
          }
        </div>
      </form>
    } @else if (shop.storefront()?.accountsEnabled) {
      <div class="card stack box">
        <h1>
          {{
            mode() === 'login'
              ? shop.t('Accedi')
              : mode() === 'register'
                ? shop.t('Crea un account')
                : shop.t('Nuova password')
          }}
        </h1>
        @if (order()) {
          <p class="muted">
            {{ shop.t('Accedi o crea un account per chiedere assistenza e seguire le risposte.') }}
          </p>
        }
        @if (shop.storefront()?.googleClientId; as clientId) {
          @if (mode() !== 'forgot') {
            <app-google-button [clientId]="clientId" (credential)="google($event)" />
          }
        }
        @if (mode() === 'forgot' && sent()) {
          <p role="status">
            {{
              shop.t(
                "Se c'è un account con questa email, ti abbiamo mandato il link per scegliere una nuova password."
              )
            }}
          </p>
        } @else {
          <form class="stack" (ngSubmit)="submit()" #f="ngForm">
            <label class="field"
              >{{ shop.t('Email') }}
              <input name="email" type="email" autocomplete="email" required [(ngModel)]="email"
            /></label>
            @if (mode() === 'register') {
              <label class="field"
                >{{ shop.t('Nome') }}
                <input name="firstName" required maxlength="100" [(ngModel)]="firstName"
              /></label>
              <label class="field"
                >{{ shop.t('Cognome') }}
                <input name="lastName" required maxlength="100" [(ngModel)]="lastName"
              /></label>
            }
            @if (mode() !== 'forgot') {
              <label class="field"
                >{{
                  shop.t(
                    'Password {0}',
                    mode() === 'register' ? shop.t('(almeno 10 caratteri)') : ''
                  )
                }}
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
                  ? shop.t('Accedi')
                  : mode() === 'register'
                    ? shop.t('Crea account')
                    : shop.t('Mandami il link')
              }}
            </button>
          </form>
        }
        <div class="switch">
          @if (mode() !== 'login') {
            <button class="link" type="button" (click)="show('login')">
              {{ shop.t('Ho già un account') }}
            </button>
          }
          @if (mode() !== 'register') {
            <button class="link" type="button" (click)="show('register')">
              {{ shop.t('Crea un account') }}
            </button>
          }
          @if (mode() === 'login') {
            <button class="link" type="button" (click)="show('forgot')">
              {{ shop.t('Password dimenticata') }}
            </button>
          }
        </div>
      </div>
    } @else if (shop.storefront()) {
      <p>
        {{
          shop.t('Questo negozio non usa gli account: segui il tuo ordine con il link ricevuto.')
        }}
      </p>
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
    app-customer-support {
      display: block;
      margin-bottom: 1rem;
    }
    .hint {
      flex-basis: 100%;
      font-size: 0.875rem;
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

  /** Dall'indirizzo: ordine su cui si chiede assistenza. */
  readonly order = input<string>();
  protected readonly mode = signal<Mode>('login');
  protected readonly orders = signal<AccountOrderResponse[] | null>(null);
  protected readonly subjects = computed<SupportSubject[]>(() =>
    (this.orders() ?? []).map((o) => ({
      topic: 'ORDER',
      reference: o.token,
      label: this.shop.t('Ordine {0}', o.number),
    })),
  );
  protected readonly translate = this.shop.t.bind(this.shop);
  protected readonly problem = this.shop.problem.bind(this.shop);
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
        this.orders.set(null);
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
    return this.shop.t(ORDER_STATUS_LABELS[status] as ShopText);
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
      error: (e: unknown) => this.error.set(this.shop.problem(e)),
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
        this.error.set(this.shop.problem(e));
      },
    });
  }
}
