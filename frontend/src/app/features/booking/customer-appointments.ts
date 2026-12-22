import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  model,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { MyAppointmentResponse } from '@core/api/generated/models';
import { AreaClienteAppuntamentiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { appointmentMoment } from './appointment-moment';

const STATUS_LABELS: Record<MyAppointmentResponse['status'], string> = {
  CONFIRMED: 'Confermato',
  RECONFIRMED: 'Confermato',
  REJECTED: 'Rifiutato dal salone',
  CANCELLED: 'Disdetto',
  COMPLETED: 'Completato',
  NO_SHOW: 'Mancato',
};

/** Appuntamenti del cliente, prima i prossimi, con la disdetta finche' il salone la accetta. */
@Component({
  selector: 'app-customer-appointments',
  imports: [RouterLink, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card stack">
      <div class="page-header">
        <h2>I tuoi appuntamenti</h2>
        <a class="btn btn--small" routerLink="/prenota">Prenota</a>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @for (a of sorted(); track a.id) {
        <div class="appointment">
          <div>
            <strong>{{ moment(a) }}</strong>
            <div>{{ a.services.join(', ') }}</div>
            <div class="muted">con {{ a.operatorName }} · {{ a.locationName }}</div>
          </div>
          <span
            class="badge"
            [class.badge--success]="active(a)"
            [class.badge--danger]="a.status === 'REJECTED'"
            >{{ labels[a.status] }}</span
          >
          @if (a.cancellableUntil) {
            @if (asking() === a.id) {
              <div class="row wide">
                <span>Vuoi davvero disdire?</span>
                <button
                  class="btn btn--small btn--danger"
                  type="button"
                  [disabled]="busy()"
                  (click)="cancel(a)"
                >
                  Sì, disdici
                </button>
                <button class="btn btn--small btn--ghost" type="button" (click)="asking.set(null)">
                  No, tienilo
                </button>
              </div>
            } @else {
              <div class="row wide">
                <button class="btn btn--small" type="button" (click)="asking.set(a.id)">
                  Disdici
                </button>
                <span class="muted">Fino al {{ until(a) }}</span>
              </div>
            }
          } @else if (active(a) && upcoming(a)) {
            <p class="muted wide">Manca poco: per disdire chiama il salone.</p>
          }
        </div>
      } @empty {
        <p class="muted">Non hai appuntamenti.</p>
      }
    </section>
  `,
  styles: `
    .page-header,
    h2 {
      margin: 0;
    }
    .appointment {
      display: grid;
      grid-template-columns: 1fr auto;
      gap: 0.6rem 1rem;
      align-items: start;
      padding-top: 0.9rem;
      border-top: 1px solid var(--color-border);
    }
    .wide {
      grid-column: 1 / -1;
      margin: 0;
    }
  `,
})
export class CustomerAppointments {
  private readonly api = inject(AreaClienteAppuntamentiService);

  readonly session = input.required<string>();
  readonly appointments = model.required<MyAppointmentResponse[]>();
  protected readonly labels = STATUS_LABELS;
  protected readonly moment = appointmentMoment;
  protected readonly asking = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Prima i prossimi, dal piu' vicino; poi quelli passati, dal piu' recente. */
  protected readonly sorted = computed(() => {
    const byDate = [...this.appointments()].sort((a, b) => a.startsAt.localeCompare(b.startsAt));
    return [
      ...byDate.filter((a) => this.upcoming(a)),
      ...byDate.filter((a) => !this.upcoming(a)).reverse(),
    ];
  });

  protected active(a: MyAppointmentResponse): boolean {
    return a.status === 'CONFIRMED' || a.status === 'RECONFIRMED';
  }

  protected upcoming(a: MyAppointmentResponse): boolean {
    return new Date(a.startsAt).getTime() > Date.now();
  }

  protected until(a: MyAppointmentResponse): string {
    return new Intl.DateTimeFormat('it', {
      dateStyle: 'medium',
      timeStyle: 'short',
      timeZone: a.timeZone,
    }).format(new Date(a.cancellableUntil!));
  }

  protected cancel(a: MyAppointmentResponse): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.customerAppointmentCancel({ 'X-Shop-Account': this.session(), id: a.id }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.asking.set(null);
        this.appointments.update((all) => all.map((x) => (x.id === updated.id ? updated : x)));
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.asking.set(null);
        this.error.set(problemMessage(e));
      },
    });
  }
}
