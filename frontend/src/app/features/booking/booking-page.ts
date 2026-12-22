import { CurrencyPipe, DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subscription, finalize } from 'rxjs';
import {
  AppointmentResponse,
  LocationResponse,
  OperatorOption,
  OperatorProposalResponse,
  ServiceResponse,
} from '@core/api/generated/models';
import { AuthSession } from '@core/auth/auth-session';
import { problemCode, problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { ThemeService } from '@core/theme/theme.service';
import { QuestionsLauncher } from '@shared/components/questions-chat/questions-launcher';
import { Alert } from '@shared/ui/alert/alert';
import { BookingService, CustomerForm } from './booking.service';
import { CustomerAccountState, useSalonOfLink } from './customer-account.state';

/**
 * Prenotazione online del cliente finale:
 * sede -> servizi (spunte, durate sommate) -> operatore (3 proposti + tendina con ricerca) -> orario -> dati.
 */
@Component({
  selector: 'app-booking-page',
  imports: [FormsModule, RouterLink, CurrencyPipe, DatePipe, Alert, QuestionsLauncher],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './booking-page.html',
  styleUrl: './booking-page.scss',
})
export class BookingPage {
  private readonly api = inject(BookingService);
  protected readonly theme = inject(ThemeService);
  protected readonly state = inject(CustomerAccountState);
  protected readonly staff = inject(AuthSession);

  protected readonly locations = signal<LocationResponse[]>([]);
  protected readonly services = signal<ServiceResponse[]>([]);
  protected readonly locationId = signal<string | null>(null);
  protected readonly selected = signal<Set<string>>(new Set());
  protected readonly proposal = signal<OperatorProposalResponse | null>(null);
  protected readonly operator = signal<OperatorOption | null>(null);
  protected readonly otherSearch = signal('');
  protected readonly date = signal(new Date(Date.now() + 86_400_000).toISOString().slice(0, 10));
  protected readonly slots = signal<string[] | null>(null);
  protected readonly slot = signal<string | null>(null);
  protected readonly booked = signal<AppointmentResponse | null>(null);
  /** Servizi arrivati: solo da qui in poi un elenco vuoto vuol dire che non ce ne sono. */
  protected readonly loaded = signal(false);
  /** Il link non porta a un salone: niente da scegliere. */
  protected readonly unavailable = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Cliente entrato nel suo account; lo staff che prenota da qui lo fa per altri. */
  protected readonly account = computed(() =>
    this.staff.loggedIn() ? null : this.state.account(),
  );

  /** Chi scrive nella chat "Domande", se e' entrato. */
  protected readonly writer = computed(() => {
    const account = this.account();
    return (
      account && {
        name: `${account.firstName} ${account.lastName}`,
        email: account.email,
      }
    );
  });
  protected readonly problem = problemMessage;

  protected customer: CustomerForm = {
    firstName: '',
    lastName: '',
    phone: '',
    email: '',
    privacyConsent: false,
    marketingConsent: false,
  };

  /** Operatori o orari in arrivo: cambiando scelta la risposta vecchia non serve piu'. */
  private request?: Subscription;

  /** Vero mentre identificazione e prenotazione sono in corso: evita invii doppi. */
  protected readonly submitting = signal(false);

  protected readonly selectedServices = computed(() =>
    this.services().filter((s) => this.selected().has(s.id)),
  );
  protected readonly totalMinutes = computed(() =>
    this.selectedServices().reduce((sum, s) => sum + s.durationMinutes, 0),
  );
  protected readonly totalPrice = computed(() =>
    this.selectedServices().reduce((sum, s) => sum + Number(s.price), 0),
  );

  constructor() {
    const tenants = inject(TenantStore);
    if (!useSalonOfLink(inject(ActivatedRoute), tenants)) {
      this.error.set('Link di prenotazione incompleto: chiedi al salone il suo link.');
      this.unavailable.set(true);
      return;
    }
    if (!this.staff.loggedIn()) {
      this.state.restore();
    }
    effect(() => {
      const account = this.account();
      if (account) {
        this.customer = {
          ...this.customer,
          firstName: this.customer.firstName || account.firstName,
          lastName: this.customer.lastName || account.lastName,
          phone: this.customer.phone || (account.phone ?? ''),
          email: this.customer.email || account.email,
        };
      }
    });
    this.api.locations().subscribe({
      next: (locations) => {
        this.locations.set(locations);
        this.locationId.set(locations[0]?.id ?? null);
      },
      error: (e: unknown) => this.failOpening(e, tenants),
    });
    this.api.services().subscribe({
      next: (s) => {
        this.services.set(s);
        this.loaded.set(true);
      },
      error: (e: unknown) => this.failOpening(e, tenants),
    });
  }

  protected toggle(serviceId: string): void {
    const next = new Set(this.selected());
    if (!next.delete(serviceId)) {
      next.add(serviceId);
    }
    this.selected.set(next);
    this.restart();
  }

  protected chooseLocation(id: string): void {
    this.locationId.set(id);
    this.restart();
  }

  /** Con altri servizi o un'altra sede operatore e orario scelti prima non valgono piu'. */
  private restart(): void {
    this.request?.unsubscribe();
    this.proposal.set(null);
    this.operator.set(null);
    this.otherSearch.set('');
    this.slots.set(null);
    this.slot.set(null);
  }

  protected findOperators(): void {
    const locationId = this.locationId();
    if (!locationId || this.selected().size === 0) {
      return;
    }
    this.error.set(null);
    this.restart();
    this.request = this.api.operators(locationId, [...this.selected()]).subscribe({
      next: (p) => this.proposal.set(p),
      error: (e: unknown) => this.fail(e),
    });
  }

  protected chooseOther(name: string): void {
    this.otherSearch.set(name);
    const match = this.proposal()?.others.find((o) => o.displayName === name);
    if (match) {
      this.chooseOperator(match);
    }
  }

  protected chooseOperator(op: OperatorOption): void {
    this.operator.set(op);
    this.loadSlots();
  }

  protected loadSlots(): void {
    const locationId = this.locationId();
    const op = this.operator();
    if (!locationId || !op) {
      return;
    }
    this.slot.set(null);
    this.slots.set(null);
    this.request?.unsubscribe();
    this.request = this.api.slots(locationId, op.id, this.date(), [...this.selected()]).subscribe({
      next: (s) => this.slots.set(s),
      error: (e: unknown) => this.fail(e),
    });
  }

  protected confirm(): void {
    const locationId = this.locationId();
    const op = this.operator();
    const startsAt = this.slot();
    if (!locationId || !op || !startsAt) {
      return;
    }
    if (this.submitting()) {
      return;
    }
    this.error.set(null);
    this.submitting.set(true);
    this.api
      .book(
        this.customer,
        { locationId, operatorId: op.id, startsAt, serviceIds: [...this.selected()] },
        this.account() ? (this.state.token() ?? undefined) : undefined,
      )
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({ next: (a) => this.booked.set(a), error: (e: unknown) => this.fail(e) });
  }

  /** Sede e servizi non si leggono: di solito il link ha un codice sbagliato o di un'azienda che non c'e' piu'. */
  private failOpening(error: unknown, tenants: TenantStore): void {
    this.unavailable.set(true);
    if (problemCode(error) === 'MALFORMED_REQUEST') {
      tenants.clear();
      this.error.set('Questo link di prenotazione non è valido: chiedi al salone quello giusto.');
      return;
    }
    if (problemCode(error) === 'TENANT_SUSPENDED') {
      this.error.set(
        'A questo link non si può prenotare: controllalo o chiedi al salone quello giusto.',
      );
      return;
    }
    this.fail(error);
  }

  private fail(error: unknown): void {
    this.error.set(problemMessage(error));
  }
}
