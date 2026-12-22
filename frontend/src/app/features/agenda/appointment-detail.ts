import { CurrencyPipe, DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { AgendaEntryResponse, OperatorResponse } from '@core/api/generated/models';
import {
  AgendaAppuntamentiService,
  AgendaPrenotazioneService,
  ClientiService,
} from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { atTime, isoDate } from './agenda-grid';

const STATUS_LABELS: Record<AgendaEntryResponse['status'], string> = {
  CONFIRMED: 'Confermato',
  RECONFIRMED: 'Riconfermato dal cliente',
  REJECTED: 'Rifiutato',
  CANCELLED: 'Disdetto',
  COMPLETED: 'Completato',
  NO_SHOW: 'Non presentato',
};

const CHANNEL_LABELS: Record<AgendaEntryResponse['channel'], string> = {
  WEB: 'online',
  TELEGRAM: 'Telegram',
  WHATSAPP: 'WhatsApp',
  STAFF: 'staff',
};

/** Dettaglio di un appuntamento con le azioni consentite dal ruolo e dallo stato. */
@Component({
  selector: 'app-appointment-detail',
  imports: [FormsModule, DatePipe, CurrencyPipe, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './appointment-detail.html',
})
export class AppointmentDetail {
  private readonly api = inject(AgendaAppuntamentiService);
  private readonly bookingApi = inject(AgendaPrenotazioneService);
  private readonly customersApi = inject(ClientiService);
  private readonly session = inject(AuthSession);

  readonly entry = input.required<AgendaEntryResponse>();
  readonly operators = input.required<OperatorResponse[]>();
  readonly changed = output<void>();
  readonly closed = output<void>();

  protected readonly statusLabels = STATUS_LABELS;
  protected readonly channelLabels = CHANNEL_LABELS;
  protected readonly canForce = this.session.can('BOOKING_FORCE');
  protected readonly canUnblock = this.session.can('AGENDA_EDIT_ALL');
  private readonly canEdit = this.session.canAny(['AGENDA_EDIT_ALL', 'AGENDA_EDIT_OWN']);

  protected readonly active = computed(() =>
    ['CONFIRMED', 'RECONFIRMED'].includes(this.entry().status),
  );
  protected readonly canReconfirm = computed(
    () => this.canEdit && this.entry().status === 'CONFIRMED',
  );
  protected readonly canReject = computed(() => {
    const until = this.entry().rejectableUntil;
    return (
      this.session.can('BOOKING_REJECT') &&
      this.active() &&
      until !== null &&
      Date.parse(until) > Date.now()
    );
  });
  protected readonly canNoShow = computed(
    () => this.canEdit && this.active() && Date.parse(this.entry().startsAt) <= Date.now(),
  );
  protected readonly canChange = computed(() => this.canEdit && this.active());
  protected readonly total = computed(() =>
    this.entry().lines.reduce((sum, l) => sum + l.price, 0),
  );
  protected readonly operatorName = computed(
    () => this.operators().find((o) => o.id === this.entry().operatorId)?.displayName ?? '',
  );

  /** Sbloccato adesso: l'elenco dell'agenda lo sapra' alla prossima lettura. */
  protected readonly unblocked = signal(false);
  protected readonly blocked = computed(() => this.entry().customerBlocked && !this.unblocked());

  protected readonly mode = signal<'view' | 'reject' | 'move'>('view');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly slots = signal<string[] | null>(null);

  protected reason = '';
  protected move = { operatorId: '', date: '', time: '', force: false };

  protected startMove(): void {
    const entry = this.entry();
    const start = new Date(entry.startsAt);
    this.move = {
      operatorId: entry.operatorId,
      date: isoDate(start),
      time: start.toTimeString().slice(0, 5),
      force: false,
    };
    this.mode.set('move');
    this.loadSlots();
  }

  protected loadSlots(): void {
    const entry = this.entry();
    if (!this.move.operatorId || !this.move.date) {
      return;
    }
    this.slots.set(null);
    this.bookingApi
      .bookingSlots({
        locationId: entry.locationId,
        operatorId: this.move.operatorId,
        date: this.move.date,
        serviceIds: entry.lines.map((l) => l.serviceId),
        online: false,
      })
      .subscribe({ next: (s) => this.slots.set(s), error: () => this.slots.set([]) });
  }

  protected pickSlot(slot: string): void {
    this.move.time = new Date(slot).toTimeString().slice(0, 5);
  }

  protected isPicked(slot: string): boolean {
    return new Date(slot).toTimeString().slice(0, 5) === this.move.time;
  }

  protected reconfirm(): void {
    this.run(this.api.appointmentReconfirm({ id: this.entry().id }));
  }

  protected cancel(): void {
    this.run(this.api.appointmentCancel({ id: this.entry().id }));
  }

  protected noShow(): void {
    this.run(this.api.appointmentNoShow({ id: this.entry().id }));
  }

  protected unblock(): void {
    this.busy.set(true);
    this.error.set(null);
    this.customersApi.customerUnblock({ id: this.entry().customerId }).subscribe({
      next: () => {
        this.busy.set(false);
        this.unblocked.set(true);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  protected reject(): void {
    this.run(
      this.api.appointmentReject({
        id: this.entry().id,
        body: { reason: this.reason.trim() || undefined },
      }),
    );
  }

  protected reschedule(): void {
    const startsAt = atTime(this.move.date, this.move.time).toISOString();
    this.run(
      this.api.appointmentReschedule({
        id: this.entry().id,
        body: { operatorId: this.move.operatorId, startsAt, force: this.move.force },
      }),
    );
  }

  private run(request: Observable<unknown>): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.changed.emit();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
