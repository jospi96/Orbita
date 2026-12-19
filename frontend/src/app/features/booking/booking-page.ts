import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { finalize } from 'rxjs';
import {
  AppointmentResponse,
  LocationResponse,
  OperatorOption,
  OperatorProposalResponse,
  ServiceResponse,
} from '@core/api/generated/models';
import { problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { ThemeService } from '@core/theme/theme.service';
import { Alert } from '@shared/ui/alert/alert';
import { BookingService, CustomerForm } from './booking.service';

/**
 * Prenotazione online del cliente finale:
 * sede -> servizi (spunte, durate sommate) -> operatore (3 proposti + tendina con ricerca) -> orario -> dati.
 */
@Component({
  selector: 'app-booking-page',
  imports: [FormsModule, CurrencyPipe, DatePipe, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './booking-page.html',
  styleUrl: './booking-page.scss',
})
export class BookingPage {
  private readonly api = inject(BookingService);
  protected readonly theme = inject(ThemeService);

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
  protected readonly error = signal<string | null>(null);

  protected customer: CustomerForm = {
    firstName: '',
    lastName: '',
    phone: '',
    email: '',
    privacyConsent: false,
    marketingConsent: false,
  };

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
    const salon = inject(ActivatedRoute).snapshot.queryParamMap.get('salone');
    const tenants = inject(TenantStore);
    if (salon) {
      tenants.set(salon);
    }
    if (!tenants.tenantId()) {
      this.error.set('Link di prenotazione incompleto: chiedi al salone il suo link.');
      return;
    }
    this.api.locations().subscribe({
      next: (locations) => {
        this.locations.set(locations);
        if (locations.length === 1) {
          this.locationId.set(locations[0].id);
        }
      },
      error: (e: unknown) => this.fail(e),
    });
    this.api
      .services()
      .subscribe({ next: (s) => this.services.set(s), error: (e: unknown) => this.fail(e) });
  }

  protected toggle(serviceId: string): void {
    const next = new Set(this.selected());
    if (!next.delete(serviceId)) {
      next.add(serviceId);
    }
    this.selected.set(next);
    this.proposal.set(null);
    this.operator.set(null);
    this.slots.set(null);
  }

  protected findOperators(): void {
    const locationId = this.locationId();
    if (!locationId || this.selected().size === 0) {
      return;
    }
    this.api.operators(locationId, [...this.selected()]).subscribe({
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
    this.api.slots(locationId, op.id, this.date(), [...this.selected()]).subscribe({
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
      .book(this.customer, {
        locationId,
        operatorId: op.id,
        startsAt,
        serviceIds: [...this.selected()],
      })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({ next: (a) => this.booked.set(a), error: (e: unknown) => this.fail(e) });
  }

  private fail(error: unknown): void {
    this.error.set(problemMessage(error));
  }
}
