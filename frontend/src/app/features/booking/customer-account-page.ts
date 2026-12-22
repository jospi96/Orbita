import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { Observable, catchError, forkJoin, of } from 'rxjs';
import { AccountOrderResponse, MyAppointmentResponse } from '@core/api/generated/models';
import {
  AreaClienteAccountService,
  AreaClienteAppuntamentiService,
  AreaClienteOrdiniService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import {
  CustomerSupport,
  SupportSubject,
} from '@shared/components/customer-support/customer-support';
import { Alert } from '@shared/ui/alert/alert';
import { ORDER_STATUS_LABELS } from '@shared/util/order-status';
import { appointmentMoment } from './appointment-moment';
import { CustomerAccountState, useSalonOfLink } from './customer-account.state';
import { CustomerAppointments } from './customer-appointments';
import { CustomerLogin } from './customer-login';

/** Area cliente del salone: appuntamenti, eventuali ordini del negozio, assistenza e dati personali. */
@Component({
  selector: 'app-customer-account-page',
  imports: [
    FormsModule,
    CurrencyPipe,
    DatePipe,
    Alert,
    CustomerAppointments,
    CustomerLogin,
    CustomerSupport,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--narrow stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (!salon) {
        <app-alert tone="info">Apri il link che ti ha dato il salone per entrare.</app-alert>
      } @else if (state.account(); as a) {
        <div class="page-header">
          <h1>Ciao {{ a.firstName }}</h1>
          <button class="btn btn--ghost" type="button" (click)="state.logout()">Esci</button>
        </div>
        @if (!a.emailVerified) {
          <div class="card stack">
            <p>
              Conferma la tua email con il link che ti abbiamo mandato a {{ a.email }}: così vedi
              anche gli appuntamenti e gli ordini fatti prima senza account.
            </p>
            @if (sent()) {
              <p role="status">Email inviata.</p>
            } @else {
              <div>
                <button class="btn btn--small" type="button" [disabled]="busy()" (click)="resend()">
                  Manda di nuovo
                </button>
              </div>
            }
          </div>
        }
        @if (loaded() && state.token(); as session) {
          <app-customer-appointments [session]="session" [(appointments)]="appointments" />
          @if (orders().length) {
            <section class="card stack">
              <h2>I tuoi ordini</h2>
              @for (o of orders(); track o.token) {
                <a class="order" [href]="o.url ?? '/shop/order/' + o.token">
                  <span
                    ><strong>{{ o.number }}</strong> · {{ o.placedAt | date: 'd MMM y' }}</span
                  >
                  <span>{{ o.statusName ?? statusLabels[o.status] }}</span>
                  <span>{{ o.total | currency: o.currency }}</span>
                  @if (o.cancellableUntil) {
                    <span class="muted hint"
                      >Puoi annullarlo fino al
                      {{ o.cancellableUntil | date: 'd MMM y, HH:mm' }}</span
                    >
                  } @else if (o.returnable) {
                    <span class="muted hint">{{
                      o.returnUntil
                        ? 'Puoi renderlo fino al ' + (o.returnUntil | date: 'd MMM y')
                        : 'Puoi chiedere il reso'
                    }}</span>
                  }
                </a>
              }
            </section>
          }
          <app-customer-support [session]="session" [subjects]="subjects()" [problem]="problem" />
        }
        <form class="card stack" (ngSubmit)="save()" #f="ngForm">
          <h2>I tuoi dati</h2>
          <p class="muted">{{ a.email }}</p>
          <div class="grid-2">
            <label class="field"
              >Nome <input name="firstName" required maxlength="100" [(ngModel)]="firstName"
            /></label>
            <label class="field"
              >Cognome <input name="lastName" required maxlength="100" [(ngModel)]="lastName"
            /></label>
            <label class="field"
              >Telefono <input name="phone" type="tel" maxlength="50" [(ngModel)]="phone"
            /></label>
          </div>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
              Salva
            </button>
            @if (saved()) {
              <span role="status">Salvato.</span>
            }
          </div>
        </form>
      } @else {
        <app-customer-login />
      }
    </section>
  `,
  styles: `
    .page-header,
    h2 {
      margin: 0;
    }
    .order {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      gap: 0.3rem 1rem;
      padding-top: 0.75rem;
      border-top: 1px solid var(--color-border);
      color: inherit;
      text-decoration: none;
    }
    .hint {
      flex-basis: 100%;
      font-size: 0.875rem;
    }
  `,
})
export class CustomerAccountPage {
  protected readonly state = inject(CustomerAccountState);
  private readonly accountApi = inject(AreaClienteAccountService);
  private readonly appointmentsApi = inject(AreaClienteAppuntamentiService);
  private readonly ordersApi = inject(AreaClienteOrdiniService);

  protected readonly salon = useSalonOfLink(inject(ActivatedRoute), inject(TenantStore));
  protected readonly statusLabels = ORDER_STATUS_LABELS;
  protected readonly problem = problemMessage;
  protected readonly appointments = signal<MyAppointmentResponse[]>([]);
  protected readonly orders = signal<AccountOrderResponse[]>([]);
  protected readonly loaded = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly sent = signal(false);
  protected readonly saved = signal(false);
  protected firstName = '';
  protected lastName = '';
  protected phone = '';

  /** Cosa si puo' indicare chiedendo assistenza. */
  protected readonly subjects = computed<SupportSubject[]>(() => [
    ...this.appointments().map((a) => ({
      topic: 'APPOINTMENT' as const,
      reference: a.id,
      label: `Appuntamento di ${appointmentMoment(a)}`,
    })),
    ...this.orders().map((o) => ({
      topic: 'ORDER' as const,
      reference: o.token,
      label: `Ordine ${o.number}`,
    })),
  ]);

  constructor() {
    if (this.salon) {
      this.state.restore();
    }
    const id = computed(() => this.state.account()?.id);
    effect(() => {
      if (id()) {
        untracked(() => this.open());
      } else {
        this.loaded.set(false);
      }
    });
  }

  protected resend(): void {
    this.run(this.accountApi.customerAreaAccountSendVerification(this.state.header()), () =>
      this.sent.set(true),
    );
  }

  protected save(): void {
    this.saved.set(false);
    const { firstName, lastName } = this;
    this.run(
      this.accountApi.customerAreaAccountUpdate({
        ...this.state.header(),
        body: { firstName, lastName, phone: this.phone || undefined },
      }),
      (account) => {
        this.state.account.set(account);
        this.saved.set(true);
      },
    );
  }

  private open(): void {
    const account = this.state.account()!;
    this.firstName = account.firstName;
    this.lastName = account.lastName;
    this.phone = account.phone ?? '';
    this.sent.set(false);
    this.saved.set(false);
    forkJoin([
      this.orFail(this.appointmentsApi.customerAppointmentMine(this.state.header())),
      this.orFail(this.ordersApi.customerAreaOrderMine(this.state.header())),
    ]).subscribe(([appointments, orders]) => {
      this.appointments.set(appointments);
      this.orders.set(orders);
      this.loaded.set(true);
    });
  }

  /** Un elenco che non si legge non nasconde il resto della pagina. */
  private orFail<T>(request: Observable<T[]>): Observable<T[]> {
    return request.pipe(
      catchError((e: unknown) => {
        this.error.set(problemMessage(e));
        return of([]);
      }),
    );
  }

  private run<T>(request: Observable<T>, done: (result: T) => void): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (result) => {
        this.busy.set(false);
        done(result);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
