import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { switchMap } from 'rxjs';
import { LocationResponse, OperatorResponse, ServiceResponse } from '@core/api/generated/models';
import {
  AgendaAppuntamentiService,
  AgendaPrenotazioneService,
  ClientiService,
} from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { atTime } from './agenda-grid';

/** Appuntamento inserito dallo staff (telefono o banco), con il canale STAFF. */
@Component({
  selector: 'app-new-appointment',
  imports: [FormsModule, DatePipe, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './new-appointment.html',
})
export class NewAppointment implements OnInit {
  private readonly bookingApi = inject(AgendaPrenotazioneService);
  private readonly appointmentsApi = inject(AgendaAppuntamentiService);
  private readonly customersApi = inject(ClientiService);

  readonly location = input.required<LocationResponse>();
  readonly operators = input.required<OperatorResponse[]>();
  readonly services = input.required<ServiceResponse[]>();
  readonly date = input.required<string>();
  readonly booked = output<void>();
  readonly closed = output<void>();

  protected readonly canForce = inject(AuthSession).can('BOOKING_FORCE');
  protected readonly slots = signal<string[] | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected customer = { firstName: '', lastName: '', phone: '', email: '' };
  protected serviceIds: string[] = [];
  protected choice = { operatorId: '', date: '', time: '', force: false };

  ngOnInit(): void {
    this.choice.date = this.date();
    this.choice.operatorId = this.operators()[0]?.id ?? '';
  }

  protected toggleService(id: string): void {
    this.serviceIds = this.serviceIds.includes(id)
      ? this.serviceIds.filter((s) => s !== id)
      : [...this.serviceIds, id];
    this.loadSlots();
  }

  protected loadSlots(): void {
    if (!this.serviceIds.length || !this.choice.operatorId || !this.choice.date) {
      this.slots.set(null);
      return;
    }
    this.slots.set(null);
    this.bookingApi
      .bookingSlots({
        locationId: this.location().id,
        operatorId: this.choice.operatorId,
        date: this.choice.date,
        serviceIds: this.serviceIds,
        online: false,
      })
      .subscribe({ next: (s) => this.slots.set(s), error: () => this.slots.set([]) });
  }

  protected pickSlot(slot: string): void {
    this.choice.time = new Date(slot).toTimeString().slice(0, 5);
  }

  protected isPicked(slot: string): boolean {
    return new Date(slot).toTimeString().slice(0, 5) === this.choice.time;
  }

  protected book(): void {
    const { email, ...names } = this.customer;
    const startsAt = atTime(this.choice.date, this.choice.time).toISOString();
    this.busy.set(true);
    this.error.set(null);
    this.customersApi
      .customerIdentify({
        body: { ...names, email: email.trim() || undefined, privacyConsent: true },
      })
      .pipe(
        switchMap(({ id }) =>
          this.appointmentsApi.appointmentBook({
            body: {
              channel: 'STAFF',
              customerId: id,
              locationId: this.location().id,
              operatorId: this.choice.operatorId,
              serviceIds: this.serviceIds,
              startsAt,
              force: this.choice.force,
            },
          }),
        ),
      )
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.booked.emit();
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }
}
