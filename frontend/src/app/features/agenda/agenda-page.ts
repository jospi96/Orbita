import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subscription, catchError, forkJoin, of } from 'rxjs';
import {
  AgendaEntryResponse,
  LocationResponse,
  OperatorResponse,
  ServiceResponse,
} from '@core/api/generated/models';
import {
  AgendaAppuntamentiService,
  AgendaCatalogoService,
  AgendaStaffService,
  SediService,
} from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Icon } from '@shared/ui/icon/icon';
import { operatorColor } from '@shared/util/operator-colors';
import { dayOfWeek } from '@shared/util/week-days';
import {
  Placed,
  addDays,
  hourMarks,
  isoDate,
  parseIsoDate,
  placeInColumn,
  startOfDay,
  startOfWeek,
  visibleRange,
} from './agenda-grid';
import { AppointmentDetail } from './appointment-detail';
import { NewAppointment } from './new-appointment';

type View = 'day' | 'week';

interface Column {
  key: string;
  title: string;
  subtitle: string | null;
  day: Date;
  entries: Placed<AgendaEntryResponse>[];
}

const PX_PER_MINUTE = 2;
const FALLBACK_COLOR = '#64748B';

/** Agenda dello staff: giorno per operatore o settimana della sede. */
@Component({
  selector: 'app-agenda-page',
  imports: [FormsModule, DatePipe, Alert, Icon, AppointmentDetail, NewAppointment],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agenda-page.html',
  styleUrl: './agenda-page.scss',
})
export class AgendaPage {
  private readonly appointmentsApi = inject(AgendaAppuntamentiService);
  private readonly session = inject(AuthSession);

  protected readonly pxPerMinute = PX_PER_MINUTE;
  protected readonly viewAll = this.session.can('AGENDA_VIEW_ALL');

  protected readonly locations = signal<LocationResponse[]>([]);
  protected readonly operators = signal<OperatorResponse[]>([]);
  protected readonly services = signal<ServiceResponse[]>([]);
  protected readonly locationId = signal<string | null>(null);
  protected readonly view = signal<View>('day');
  protected readonly date = signal(startOfDay(new Date()));
  protected readonly operatorFilter = signal<string | null>(null);
  protected readonly entries = signal<AgendaEntryResponse[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly selected = signal<AgendaEntryResponse | null>(null);
  protected readonly creating = signal(false);

  protected readonly location = computed(
    () => this.locations().find((l) => l.id === this.locationId()) ?? null,
  );
  protected readonly days = computed(() => {
    const date = this.date();
    if (this.view() === 'day') {
      return [date];
    }
    const monday = startOfWeek(date);
    return Array.from({ length: 7 }, (_, i) => addDays(monday, i));
  });
  protected readonly range = computed(() =>
    visibleRange(this.location()?.openingHours ?? [], this.days()),
  );
  /** Vista giorno su un giorno senza orari di apertura della sede. */
  protected readonly closed = computed(() => {
    const location = this.location();
    if (!location || this.view() !== 'day') {
      return false;
    }
    const day = dayOfWeek(this.date());
    return !location.openingHours.some((h) => h.dayOfWeek === day);
  });
  protected readonly marks = computed(() => hourMarks(this.range()));
  protected readonly height = computed(
    () => (this.range().end - this.range().start) * PX_PER_MINUTE,
  );

  /** Operatori della sede, con l'eventuale filtro. Senza AGENDA_VIEW_ALL solo il proprio. */
  protected readonly visibleOperators = computed(() => {
    const locationId = this.locationId();
    const userId = this.session.user()?.id;
    const filter = this.operatorFilter();
    return this.operators().filter(
      (o) =>
        o.active &&
        (!locationId || o.locationIds.includes(locationId)) &&
        (this.viewAll || o.userId === userId) &&
        (!filter || o.id === filter),
    );
  });
  private readonly colors = computed(
    () => new Map(this.operators().map((o, i) => [o.id, operatorColor(o.color, i)] as const)),
  );
  private readonly operatorNames = computed(
    () => new Map(this.operators().map((o) => [o.id, o.displayName] as const)),
  );

  /**
   * Colonne del calendario: nella vista giorno una per operatore, nella vista settimana una per
   * giorno con gli appuntamenti di tutti gli operatori visibili.
   */
  protected readonly columns = computed<Column[]>(() => {
    const range = this.range();
    const entries = this.entries();
    if (this.view() === 'day') {
      const day = this.date();
      return this.visibleOperators().map((o) => ({
        key: o.id,
        title: o.displayName,
        subtitle: null,
        day,
        entries: placeInColumn(
          entries.filter((e) => e.operatorId === o.id),
          day,
          range,
          PX_PER_MINUTE,
        ),
      }));
    }
    const visible = new Set(this.visibleOperators().map((o) => o.id));
    return this.days().map((day) => {
      const next = addDays(day, 1).getTime();
      return {
        key: isoDate(day),
        title: day.toLocaleDateString('it-IT', { weekday: 'short' }),
        subtitle: day.toLocaleDateString('it-IT', { day: 'numeric', month: 'short' }),
        day,
        entries: placeInColumn(
          entries.filter((e) => {
            const start = Date.parse(e.startsAt);
            return visible.has(e.operatorId) && start >= day.getTime() && start < next;
          }),
          day,
          range,
          PX_PER_MINUTE,
        ),
      };
    });
  });

  /**
   * Larghezze delle colonne. Nella settimana un giorno con appuntamenti affiancati si allarga, cosi'
   * i nomi restano leggibili; i giorni vuoti cedono spazio.
   */
  protected readonly tracks = computed(() => {
    const week = this.view() === 'week';
    const widths = this.columns().map((c) => {
      const lanes = Math.max(0, ...c.entries.map((e) => e.lanes));
      return week ? Math.max(6, lanes * 4.5) : 9;
    });
    return widths.map((rem) => `minmax(${rem}rem, ${week ? rem : 1}fr)`).join(' ') || '1fr';
  });

  protected readonly title = computed(() => {
    const days = this.days();
    if (days.length === 1) {
      return days[0].toLocaleDateString('it-IT', {
        weekday: 'long',
        day: 'numeric',
        month: 'long',
        year: 'numeric',
      });
    }
    const first = days[0].toLocaleDateString('it-IT', { day: 'numeric', month: 'short' });
    const last = days[6].toLocaleDateString('it-IT', {
      day: 'numeric',
      month: 'short',
      year: 'numeric',
    });
    return `${first} - ${last}`;
  });

  constructor() {
    forkJoin([
      inject(SediService).locationList(),
      inject(AgendaStaffService).staffList(),
      // Senza catalogo l'agenda resta consultabile: manca solo la scelta dei servizi.
      inject(AgendaCatalogoService)
        .catalogServices()
        .pipe(catchError(() => of([]))),
    ]).subscribe({
      next: ([locations, operators, services]) => {
        this.locations.set(locations);
        this.operators.set(operators);
        this.services.set(services);
        this.locationId.set(locations[0]?.id ?? null);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    effect(() => this.load());
    inject(DestroyRef).onDestroy(() => this.loading$?.unsubscribe());
  }

  protected isoDate(date: Date): string {
    return isoDate(date);
  }

  protected setDate(value: string): void {
    if (value) {
      this.date.set(parseIsoDate(value));
    }
  }

  /** Avanti o indietro di un giorno o di una settimana, secondo la vista. */
  protected move(step: number): void {
    this.date.update((d) => addDays(d, step * (this.view() === 'day' ? 1 : 7)));
  }

  protected today(): void {
    this.date.set(startOfDay(new Date()));
  }

  protected openDay(day: Date): void {
    this.date.set(day);
    this.view.set('day');
  }

  protected color(entry: AgendaEntryResponse): string {
    return this.colors().get(entry.operatorId) ?? FALLBACK_COLOR;
  }

  /** Vista giorno: la chiave della colonna e' l'operatore. */
  protected columnColor(operatorId: string): string {
    return this.colors().get(operatorId) ?? FALLBACK_COLOR;
  }

  protected operatorName(id: string): string {
    return this.operatorNames().get(id) ?? '';
  }

  protected markLabel(minutes: number): string {
    return `${String(Math.floor(minutes / 60)).padStart(2, '0')}:00`;
  }

  protected serviceNames(entry: AgendaEntryResponse): string {
    return entry.lines.map((l) => l.serviceName).join(', ');
  }

  /** Dopo una modifica dal dettaglio o una nuova prenotazione. */
  protected changed(): void {
    this.selected.set(null);
    this.creating.set(false);
    this.load();
  }

  /** Richiesta dell'agenda in corso: una nuova la sostituisce, cosi' non vince una risposta lenta. */
  private loading$?: Subscription;

  /** Carica gli appuntamenti del periodo mostrato; parte di nuovo a ogni cambio di sede, giorno o vista. */
  private load(): void {
    const locationId = this.locationId();
    const days = this.days();
    if (!locationId) {
      return;
    }
    const from = days[0];
    const to = addDays(days[days.length - 1], 1);
    this.loading$?.unsubscribe();
    this.loading.set(true);
    this.error.set(null);
    this.loading$ = this.appointmentsApi
      .appointmentAgenda({ locationId, from: from.toISOString(), to: to.toISOString() })
      .subscribe({
        next: (list) => {
          this.loading.set(false);
          this.entries.set(list);
        },
        error: (e: unknown) => {
          this.loading.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }
}
