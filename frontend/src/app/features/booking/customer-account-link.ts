import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AreaClienteAccountService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { Alert } from '@shared/ui/alert/alert';
import { CustomerAccountState, useSalonOfLink } from './customer-account.state';

/** Pagina aperta dai link nelle email del salone: verifica dell'indirizzo o nuova password. */
@Component({
  selector: 'app-customer-account-link',
  imports: [FormsModule, RouterLink, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack box">
      <h1>{{ purpose() === 'verify' ? 'Conferma email' : 'Nuova password' }}</h1>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (done()) {
        <p role="status">
          {{
            purpose() === 'verify'
              ? 'La tua email è confermata.'
              : 'Password cambiata: ora puoi accedere.'
          }}
        </p>
      } @else if (purpose() === 'reset') {
        <form class="stack" (ngSubmit)="reset()" #f="ngForm">
          <label class="field"
            >Nuova password
            <input
              name="password"
              type="password"
              autocomplete="new-password"
              required
              minlength="10"
              maxlength="72"
              [(ngModel)]="password"
            />
            <small>Almeno 10 caratteri.</small>
          </label>
          <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
            Cambia password
          </button>
        </form>
      }
      <p><a routerLink="/prenota/account">Vai alla tua area cliente</a></p>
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
export class CustomerAccountLinkPage implements OnInit {
  private readonly api = inject(AreaClienteAccountService);
  private readonly state = inject(CustomerAccountState);

  /** Dalla rotta: cosa fa il link. */
  readonly purpose = input.required<'verify' | 'reset'>();
  /** Dall'indirizzo: il segreto ricevuto via email. */
  readonly token = input('');
  protected readonly done = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected password = '';

  constructor() {
    useSalonOfLink(inject(ActivatedRoute), inject(TenantStore));
  }

  ngOnInit(): void {
    if (this.purpose() === 'verify') {
      this.api.customerAreaAccountVerify({ body: { token: this.token() } }).subscribe({
        next: () => this.done.set(true),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
    }
  }

  protected reset(): void {
    this.busy.set(true);
    this.error.set(null);
    const body = { token: this.token(), password: this.password };
    this.api.customerAreaAccountResetPassword({ body }).subscribe({
      next: () => {
        this.busy.set(false);
        this.done.set(true);
        // Il cambio chiude tutte le sessioni, anche quella di questo browser.
        this.state.forget();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
