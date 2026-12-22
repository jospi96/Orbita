import {
  TimeEntryDto,
  TimesheetResponse,
  TimesheetWork,
  WorkDay,
} from '@core/api/generated/models';

/** Ore scritte, per giorno e lavoro. */
export type Cells = Readonly<Record<string, number>>;

export function cellKey(day: string, workId: string): string {
  return `${day}|${workId}`;
}

export function toCells(entries: readonly TimeEntryDto[]): Cells {
  return Object.fromEntries(entries.map((e) => [cellKey(e.day, e.workId), e.hours]));
}

export function toEntries(cells: Cells): TimeEntryDto[] {
  return Object.entries(cells).map(([key, hours]) => {
    const [day, workId] = key.split('|');
    return { day, workId, hours };
  });
}

/** Scrive una casella; vuota o a zero sparisce. */
export function writeCell(cells: Cells, key: string, hours: number | null): Cells {
  const next = { ...cells };
  if (hours) {
    next[key] = hours;
  } else {
    delete next[key];
  }
  return next;
}

export function dayTotal(cells: Cells, day: string): number {
  return Object.entries(cells)
    .filter(([key]) => key.startsWith(`${day}|`))
    .reduce((sum, [, hours]) => sum + hours, 0);
}

export function workTotal(cells: Cells, workId: string): number {
  return Object.entries(cells)
    .filter(([key]) => key.endsWith(`|${workId}`))
    .reduce((sum, [, hours]) => sum + hours, 0);
}

/** Ore attese quel giorno, tolte le assenze approvate. */
export function expectedOn(day: WorkDay): number {
  return day.hours - day.absenceHours;
}

export function canWrite(work: TimesheetWork, day: string): boolean {
  return (
    work.open && (!work.startsOn || day >= work.startsOn) && (!work.endsOn || day <= work.endsOn)
  );
}

/** Mette le ore attese su un lavoro nei giorni in cui non si è scritto niente. */
export function fillEmptyDays(sheet: TimesheetResponse, cells: Cells, work: TimesheetWork): Cells {
  return sheet.days
    .filter((d) => expectedOn(d) > 0 && dayTotal(cells, d.day) === 0 && canWrite(work, d.day))
    .reduce(
      (all, d) => writeCell(all, cellKey(d.day, work.id), Math.floor(expectedOn(d) * 2) / 2),
      cells,
    );
}

/** Giorni lavorativi con meno ore di quelle attese. */
export function incompleteDays(sheet: TimesheetResponse, cells: Cells): number {
  // Il server accetta solo mezz'ore: un orario di 7 ore e 36 si considera pieno a 7,5.
  return sheet.days.filter((d) => expectedOn(d) - dayTotal(cells, d.day) >= 0.5).length;
}

/** Giorni con più ore di quante ne lascia un'assenza approvata. */
export function clashingDays(sheet: TimesheetResponse, cells: Cells): number {
  return sheet.days.filter((d) => d.absenceHours > 0 && dayTotal(cells, d.day) > expectedOn(d))
    .length;
}

/** Cosa controllare prima di mandare o approvare un mese. */
export function hoursWarnings(sheet: TimesheetResponse, cells: Cells): string[] {
  const days = (n: number) => (n === 1 ? 'Un giorno ha' : `${n} giorni hanno`);
  const missing = incompleteDays(sheet, cells);
  const clashing = clashingDays(sheet, cells);
  return [
    ...(missing ? [`${days(missing)} meno ore del previsto.`] : []),
    ...(clashing ? [`${days(clashing)} ore di lavoro anche se c’è un’assenza approvata.`] : []),
  ];
}

/** Le commesse si vedono sempre, le attività interne solo se servono. */
export function shownWorks(
  works: readonly TimesheetWork[],
  cells: Cells,
  added: readonly string[],
): TimesheetWork[] {
  return works.filter((w) => w.project || added.includes(w.id) || workTotal(cells, w.id) > 0);
}
