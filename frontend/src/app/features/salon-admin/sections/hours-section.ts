import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LocationResponse, OpeningHoursDto } from '@core/api/generated/models';
import { SediService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { DayOfWeek, WEEK_DAYS, shortTime } from '@shared/util/week-days';

interface Band {
  opensAt: string;
  closesAt: string;
}

type WeekPlan = Record<DayOfWeek, Band[]>;

/** Orari di apertura di una sede, con piu' fasce al giorno (per esempio la pausa pranzo). */
@Component({
  selector: 'app-hours-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (locations().length > 1) {
        <label class="field">
          Sede
          <select [ngModel]="locationId()" (ngModelChange)="pick($event)">
            @for (l of locations(); track l.id) {
              <option [value]="l.id">{{ l.name }}</option>
            }
          </select>
        </label>
      }
      @if (plan(); as week) {
        <form class="card stack" (ngSubmit)="save(week)">
          @for (d of days; track d.code) {
            <div class="day">
              <strong>{{ d.label }}</strong>
              <div class="stack">
                @for (b of week[d.code]; track $index; let i = $index) {
                  <div class="row">
                    <input
                      type="time"
                      required
                      [name]="d.code + '-open-' + i"
                      [attr.aria-label]="d.label + ' apertura'"
                      [(ngModel)]="b.opensAt"
                    />
                    <span>–</span>
                    <input
                      type="time"
                      required
                      [name]="d.code + '-close-' + i"
                      [attr.aria-label]="d.label + ' chiusura'"
                      [(ngModel)]="b.closesAt"
                    />
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="removeBand(week, d.code, i)"
                    >
                      Rimuovi
                    </button>
                  </div>
                } @empty {
                  <span class="muted">Chiuso</span>
                }
              </div>
              <button
                class="btn btn--ghost btn--small"
                type="button"
                (click)="addBand(week, d.code)"
              >
                Aggiungi fascia
              </button>
            </div>
          }
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva orari</button>
          </div>
        </form>
      }
    </div>
  `,
  styles: `
    .day {
      display: grid;
      grid-template-columns: 8rem 1fr auto;
      gap: 0.75rem;
      align-items: start;
      padding-bottom: 0.75rem;
      border-bottom: 1px solid var(--color-border);
    }
    .day > strong,
    .day .muted {
      line-height: 2.5rem;
      font-weight: 500;
    }
    .day .stack {
      gap: 0.5rem;
    }
    input[type='time'] {
      width: 7.5rem;
    }
    @media (max-width: 640px) {
      .day {
        grid-template-columns: 1fr auto;
      }
      .day .stack {
        grid-row: 2;
        grid-column: 1 / -1;
      }
    }
  `,
})
export class HoursSection {
  private readonly api = inject(SediService);

  protected readonly days = WEEK_DAYS;
  protected readonly locations = signal<LocationResponse[]>([]);
  protected readonly locationId = signal<string | null>(null);
  protected readonly plan = signal<WeekPlan | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.api.locationList().subscribe({
      next: (list) => {
        this.locations.set(list);
        if (list.length) {
          this.pick(list[0].id);
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected pick(id: string): void {
    const location = this.locations().find((l) => l.id === id);
    this.locationId.set(id);
    this.plan.set(location ? toPlan(location.openingHours) : null);
  }

  protected addBand(week: WeekPlan, day: DayOfWeek): void {
    const last = week[day].at(-1);
    week[day] = [
      ...week[day],
      last
        ? { opensAt: last.closesAt, closesAt: '19:00' }
        : { opensAt: '09:00', closesAt: '19:00' },
    ];
  }

  protected removeBand(week: WeekPlan, day: DayOfWeek, index: number): void {
    week[day] = week[day].filter((_, i) => i !== index);
  }

  protected save(week: WeekPlan): void {
    const id = this.locationId();
    if (!id) {
      return;
    }
    const openingHours: OpeningHoursDto[] = WEEK_DAYS.flatMap((d) =>
      week[d.code].map((b) => ({ dayOfWeek: d.code, opensAt: b.opensAt, closesAt: b.closesAt })),
    );
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    this.api.locationUpdateOpeningHours({ id, body: { openingHours } }).subscribe({
      next: (saved) => {
        this.busy.set(false);
        this.locations.update((list) => list.map((l) => (l.id === saved.id ? saved : l)));
        this.plan.set(toPlan(saved.openingHours));
        this.notice.set('Orari salvati.');
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}

function toPlan(hours: OpeningHoursDto[]): WeekPlan {
  const plan = Object.fromEntries(WEEK_DAYS.map((d) => [d.code, [] as Band[]])) as WeekPlan;
  for (const h of [...hours].sort((a, b) => a.opensAt.localeCompare(b.opensAt))) {
    plan[h.dayOfWeek].push({ opensAt: shortTime(h.opensAt), closesAt: shortTime(h.closesAt) });
  }
  return plan;
}
