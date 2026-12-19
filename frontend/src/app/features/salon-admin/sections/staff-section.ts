import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, Subscription, catchError, forkJoin, of } from 'rxjs';
import {
  LocationResponse,
  MemberResponse,
  OperatorResponse,
  SkillResponse,
  WorkShiftResponse,
} from '@core/api/generated/models';
import {
  AgendaCatalogoService,
  AgendaStaffService,
  SediService,
  UtentiDelSaloneService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { operatorColor } from '@shared/util/operator-colors';
import { DAY_LABELS, DayOfWeek, WEEK_DAYS, shortTime } from '@shared/util/week-days';

interface OperatorDraft {
  id: string;
  displayName: string;
  priority: number;
  color: string;
  active: boolean;
  bookableOnline: boolean;
  userId: string | null;
  locationIds: string[];
}

/**
 * Staff del salone: dati degli operatori e priorita' di proposta, matrice delle competenze e turni
 * settimanali.
 */
@Component({
  selector: 'app-staff-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './staff-section.html',
  styleUrl: './staff-section.scss',
})
export class StaffSection {
  private readonly api = inject(AgendaStaffService);

  protected readonly days = WEEK_DAYS;
  protected readonly dayLabels = DAY_LABELS;
  protected readonly shortTime = shortTime;

  protected readonly operators = signal<OperatorDraft[]>([]);
  protected readonly skillsByOperator = signal<Record<string, string[]>>({});
  protected readonly skills = signal<SkillResponse[]>([]);
  protected readonly locations = signal<LocationResponse[]>([]);
  protected readonly members = signal<MemberResponse[]>([]);
  protected readonly locationNames = computed(
    () => new Map(this.locations().map((l) => [l.id, l.name] as const)),
  );

  protected readonly selectedId = signal<string | null>(null);
  protected readonly selected = computed(
    () => this.operators().find((o) => o.id === this.selectedId()) ?? null,
  );
  protected readonly shifts = signal<WorkShiftResponse[]>([]);

  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected newName = '';
  protected shiftDraft: {
    dayOfWeek: DayOfWeek;
    locationId: string;
    startsAt: string;
    endsAt: string;
  } = { dayOfWeek: 'MONDAY', locationId: '', startsAt: '09:00', endsAt: '18:00' };

  constructor() {
    forkJoin([
      this.api.staffList({ includeInactive: true }),
      inject(AgendaCatalogoService).catalogSkills(),
      inject(SediService).locationList(),
      // L'elenco degli account serve solo a collegarli agli operatori: senza permesso resta vuoto.
      inject(UtentiDelSaloneService)
        .userList()
        .pipe(catchError(() => of([]))),
    ]).subscribe({
      next: ([operators, skills, locations, members]) => {
        this.setOperators(operators);
        this.skills.set(skills);
        this.locations.set(locations);
        this.members.set(members);
        this.shiftDraft.locationId = locations[0]?.id ?? '';
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected create(): void {
    const locationIds = this.locations().map((l) => l.id);
    const priority = this.operators().length + 1;
    this.run(
      this.api.staffCreate({ body: { displayName: this.newName.trim(), locationIds, priority } }),
      (created) => {
        this.newName = '';
        this.operators.update((list) => [...list, toDraft(created, list.length)]);
        this.skillsByOperator.update((map) => ({ ...map, [created.id]: created.skillIds }));
        this.notice.set(`${created.displayName} aggiunto allo staff.`);
      },
    );
  }

  protected save(draft: OperatorDraft): void {
    const { id, userId, ...rest } = draft;
    this.run(
      this.api.staffUpdate({ id, body: { ...rest, userId: userId ?? undefined } }),
      (saved) => {
        this.operators.update((list) =>
          list
            .map((o, i) => (o.id === saved.id ? toDraft(saved, i) : o))
            .sort((a, b) => a.priority - b.priority || a.displayName.localeCompare(b.displayName)),
        );
        this.notice.set(`${saved.displayName} aggiornato.`);
      },
    );
  }

  protected hasSkill(operatorId: string, skillId: string): boolean {
    return this.skillsByOperator()[operatorId]?.includes(skillId) ?? false;
  }

  protected toggleSkill(operatorId: string, skillId: string): void {
    const current = this.skillsByOperator()[operatorId] ?? [];
    const next = current.includes(skillId)
      ? current.filter((s) => s !== skillId)
      : [...current, skillId];
    this.run(this.api.staffReplaceSkills({ id: operatorId, body: next }), (saved) =>
      this.skillsByOperator.update((map) => ({ ...map, [saved.id]: saved.skillIds })),
    );
  }

  private shiftsRequest?: Subscription;

  protected select(operatorId: string): void {
    this.selectedId.set(operatorId);
    this.shifts.set([]);
    this.shiftsRequest?.unsubscribe();
    this.shiftsRequest = this.api.staffShifts({ id: operatorId }).subscribe({
      next: (list) => this.shifts.set(sortShifts(list)),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected addShift(operatorId: string): void {
    this.run(this.api.staffAddShift({ id: operatorId, body: this.shiftDraft }), (shift) =>
      this.shifts.update((list) => sortShifts([...list, shift])),
    );
  }

  protected removeShift(shift: WorkShiftResponse): void {
    this.run(this.api.staffRemoveShift({ id: shift.operatorId, shiftId: shift.id }), () =>
      this.shifts.update((list) => list.filter((s) => s.id !== shift.id)),
    );
  }

  private setOperators(list: OperatorResponse[]): void {
    this.operators.set(list.map((o, i) => toDraft(o, i)));
    this.skillsByOperator.set(Object.fromEntries(list.map((o) => [o.id, o.skillIds])));
  }

  /** Una modifica alla volta: i comandi restano disabilitati finche' la precedente non risponde. */
  private run<T>(request: Observable<T>, done: (value: T) => void): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: (value) => {
        this.busy.set(false);
        done(value);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}

function toDraft(operator: OperatorResponse, index: number): OperatorDraft {
  return {
    id: operator.id,
    displayName: operator.displayName,
    priority: operator.priority,
    color: operatorColor(operator.color, index),
    active: operator.active,
    bookableOnline: operator.bookableOnline,
    userId: operator.userId,
    locationIds: [...operator.locationIds],
  };
}

function sortShifts(list: WorkShiftResponse[]): WorkShiftResponse[] {
  const order = WEEK_DAYS.map((d) => d.code);
  return [...list].sort(
    (a, b) =>
      order.indexOf(a.dayOfWeek) - order.indexOf(b.dayOfWeek) ||
      a.startsAt.localeCompare(b.startsAt),
  );
}
