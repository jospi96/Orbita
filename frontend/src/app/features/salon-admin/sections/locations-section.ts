import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { LocationResponse, OpeningHoursDto } from '@core/api/generated/models';
import { SediService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { DayOfWeek } from '@shared/util/week-days';
import { HoursSection } from './hours-section';
import { LocationEditor } from './location-editor';

const FIRST_LOCATION_DAYS: readonly DayOfWeek[] = [
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
];

/** Sedi dell'azienda: aggiunta, modifica, chiusura e orari di apertura. */
@Component({
  selector: 'app-locations-section',
  imports: [Alert, HoursSection, LocationEditor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="head">
        <p class="muted">
          Le sedi in cui si lavora e si prenota. Una sede chiusa sparisce dall’agenda e dalle
          prenotazioni, ma i suoi dati restano.
        </p>
        <button class="btn btn--primary" type="button" (click)="edit(null)">Nuova sede</button>
      </div>
      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Sede</th>
              <th scope="col">Stato</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (l of locations(); track l.id) {
              <tr>
                <td>
                  <span class="name">{{ l.name }}</span>
                  <small class="muted">{{ l.address ?? 'Indirizzo non indicato' }}</small>
                </td>
                <td>
                  @if (l.active) {
                    <span class="badge badge--success">Aperta</span>
                  } @else {
                    <span class="badge">Chiusa</span>
                  }
                </td>
                <td class="actions">
                  <button class="btn btn--ghost btn--small" type="button" (click)="edit(l)">
                    Modifica
                  </button>
                  <button
                    class="btn btn--ghost btn--small"
                    type="button"
                    [attr.aria-pressed]="selectedId() === l.id"
                    (click)="selectedId.set(l.id)"
                  >
                    Orari
                  </button>
                  @if (closing() === l.id) {
                    <button
                      class="btn btn--danger btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="toggle(l)"
                    >
                      Conferma
                    </button>
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="closing.set(null)"
                    >
                      Annulla
                    </button>
                  } @else if (l.active) {
                    <button
                      class="btn btn--danger btn--small"
                      type="button"
                      (click)="closing.set(l.id)"
                    >
                      Chiudi sede
                    </button>
                  } @else {
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="toggle(l)"
                    >
                      Riapri
                    </button>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="3" class="muted">Nessuna sede: aggiungi la prima.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      @if (selected(); as location) {
        <app-hours-section [location]="location" (saved)="replace($event)" />
      }
    </div>
    @if (editing(); as target) {
      <app-location-editor
        [location]="target.location"
        [initialHours]="initialHours()"
        (saved)="onSaved($event, !target.location)"
        (closed)="editing.set(null)"
      />
    }
  `,
  styles: `
    .head {
      display: flex;
      flex-wrap: wrap;
      gap: 1rem;
      justify-content: space-between;
      align-items: center;
    }
    .head p {
      margin: 0;
      max-width: 42rem;
    }
    .name {
      font-weight: 500;
    }
    small {
      display: block;
    }
  `,
})
export class LocationsSection {
  private readonly api = inject(SediService);

  protected readonly locations = signal<LocationResponse[]>([]);
  protected readonly selectedId = signal<string | null>(null);
  protected readonly selected = computed(
    () => this.locations().find((l) => l.id === this.selectedId()) ?? null,
  );
  /** Sede aperta nell'editor; `location` nulla per una nuova. */
  protected readonly editing = signal<{ location: LocationResponse | null } | null>(null);
  protected readonly closing = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  /** Una sede nuova parte con gli orari di quella che c'è già, o da martedì a sabato. */
  protected readonly initialHours = computed<OpeningHoursDto[]>(
    () =>
      this.locations().find((l) => l.active)?.openingHours ??
      FIRST_LOCATION_DAYS.map((dayOfWeek) => ({ dayOfWeek, opensAt: '09:00', closesAt: '19:00' })),
  );

  constructor() {
    this.api.locationList({ includeInactive: true }).subscribe({
      next: (list) => {
        this.locations.set(list);
        this.selectedId.set((list.find((l) => l.active) ?? list[0])?.id ?? null);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected edit(location: LocationResponse | null): void {
    this.clearMessages();
    this.editing.set({ location });
  }

  protected onSaved(saved: LocationResponse, created: boolean): void {
    this.editing.set(null);
    if (created) {
      this.locations.update((list) => [...list, saved]);
      this.selectedId.set(saved.id);
      this.notice.set(`${saved.name} creata: controlla qui sotto i suoi orari.`);
    } else {
      this.replace(saved);
      this.notice.set(`${saved.name} salvata.`);
    }
  }

  protected toggle(location: LocationResponse): void {
    const params = { id: location.id };
    this.clearMessages();
    this.busy.set(true);
    const request = location.active
      ? this.api.locationClose(params)
      : this.api.locationReopen(params);
    request.subscribe({
      next: (saved) => {
        this.busy.set(false);
        this.closing.set(null);
        this.replace(saved);
        this.notice.set(`${saved.name} ${saved.active ? 'riaperta' : 'chiusa'}.`);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.closing.set(null);
        this.error.set(problemMessage(e));
      },
    });
  }

  protected replace(saved: LocationResponse): void {
    this.locations.update((list) => list.map((l) => (l.id === saved.id ? saved : l)));
  }

  private clearMessages(): void {
    this.error.set(null);
    this.notice.set(null);
  }
}
