import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { NegozioOnlineAccountService } from '@core/api/generated/services';
import { Alert } from '@shared/ui/alert/alert';
import { ShopAccountState } from './shop-account.state';
import { ShopState } from './shop.state';

/** Pagina aperta dai link nelle email dell'account: verifica dell'indirizzo o nuova password. */
@Component({
  selector: 'app-shop-account-link',
  imports: [FormsModule, RouterLink, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack box">
      <h1>{{ purpose() === 'verify' ? shop.t('Conferma email') : shop.t('Nuova password') }}</h1>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (done()) {
        <p role="status">
          {{
            purpose() === 'verify'
              ? shop.t('La tua email è confermata.')
              : shop.t('Password cambiata: ora puoi accedere.')
          }}
        </p>
      } @else if (purpose() === 'reset') {
        <form class="stack" (ngSubmit)="reset()" #f="ngForm">
          <label class="field"
            >{{ shop.t('Nuova password (almeno 10 caratteri)') }}
            <input
              name="password"
              type="password"
              autocomplete="new-password"
              required
              minlength="10"
              maxlength="72"
              [(ngModel)]="password"
          /></label>
          <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
            {{ shop.t('Cambia password') }}
          </button>
        </form>
      }
      <p>
        <a [routerLink]="[shop.base, 'account']">{{ shop.t('Vai al tuo account') }}</a>
      </p>
    </div>
  `,
  styles: `
    .box {
      max-width: 26rem;
      margin: 0 auto;
    }
  `,
})
export class ShopAccountLinkPage implements OnInit {
  protected readonly shop = inject(ShopState);
  private readonly state = inject(ShopAccountState);
  private readonly api = inject(NegozioOnlineAccountService);

  /** Dalla rotta: cosa fa il link. */
  readonly purpose = input.required<'verify' | 'reset'>();
  /** Dall'indirizzo: il segreto ricevuto via email. */
  readonly token = input('');
  protected readonly done = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected password = '';

  ngOnInit(): void {
    if (this.purpose() === 'verify') {
      this.api.shopAccountVerify({ body: { token: this.token() } }).subscribe({
        next: () => {
          this.done.set(true);
          this.state.account.update((a) => (a ? { ...a, emailVerified: true } : a));
        },
        error: (e: unknown) => this.error.set(this.shop.problem(e)),
      });
    }
  }

  protected reset(): void {
    this.busy.set(true);
    this.error.set(null);
    this.api
      .shopAccountResetPassword({ body: { token: this.token(), password: this.password } })
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.done.set(true);
          // Il cambio chiude tutte le sessioni, anche quella di questo browser.
          this.state.forget();
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(this.shop.problem(e));
        },
      });
  }
}
