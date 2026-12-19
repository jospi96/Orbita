import { OpeningHoursDto } from '@core/api/generated/models';
import { dayOfWeek, minutesOf } from '@shared/util/week-days';

/** Fascia oraria mostrata quando la sede non ha orari per il giorno. */
const FALLBACK = { start: 8 * 60, end: 20 * 60 };

/** Qualsiasi cosa con un inizio e una fine (istanti ISO), da disegnare in colonna. */
export interface Timed {
  id: string;
  startsAt: string;
  endsAt: string;
}

/** Posizione in pixel di un elemento nella colonna e corsia occupata tra quelle sovrapposte. */
export interface Placed<T extends Timed> {
  item: T;
  top: number;
  height: number;
  lane: number;
  lanes: number;
}

/** Mezzanotte locale della data. */
export function startOfDay(date: Date): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate());
}

/** Stessa ora locale spostata di `days` giorni, anche a cavallo dell'ora legale. */
export function addDays(date: Date, days: number): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate() + days);
}

/** Lunedi' della settimana della data. */
export function startOfWeek(date: Date): Date {
  return addDays(startOfDay(date), -((date.getDay() + 6) % 7));
}

/** Data locale nel formato degli input "date" e dell'API ("2026-12-21"). */
export function isoDate(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** Data locale da "2026-12-21" (new Date() la leggerebbe in UTC). */
export function parseIsoDate(value: string): Date {
  const [y, m, d] = value.split('-').map(Number);
  return new Date(y, m - 1, d);
}

/** Istante di una data e di un orario locali ("2026-12-21", "10:30"). */
export function atTime(day: string, time: string): Date {
  const date = parseIsoDate(day);
  const minutes = minutesOf(time);
  date.setHours(Math.floor(minutes / 60), minutes % 60);
  return date;
}

/** Intervallo in minuti da mostrare: dall'apertura piu' presto alla chiusura piu' tardi dei giorni. */
export function visibleRange(
  hours: readonly OpeningHoursDto[],
  days: readonly Date[],
): { start: number; end: number } {
  const codes = new Set(days.map(dayOfWeek));
  const bands = hours.filter((h) => codes.has(h.dayOfWeek));
  if (!bands.length) {
    return FALLBACK;
  }
  const start = Math.min(...bands.map((b) => minutesOf(b.opensAt)));
  const end = Math.max(...bands.map((b) => minutesOf(b.closesAt)));
  return { start: Math.floor(start / 60) * 60, end: Math.ceil(end / 60) * 60 };
}

/** Ore intere da etichettare sull'asse. */
export function hourMarks(range: { start: number; end: number }): number[] {
  const marks: number[] = [];
  for (let m = range.start; m < range.end; m += 60) {
    marks.push(m);
  }
  return marks;
}

/**
 * Posiziona gli appuntamenti di una colonna. Quelli che si sovrappongono (per esempio forzati o di
 * operatori diversi nella vista settimana) si dividono la larghezza in corsie.
 */
export function placeInColumn<T extends Timed>(
  items: readonly T[],
  day: Date,
  range: { start: number; end: number },
  pxPerMinute: number,
): Placed<T>[] {
  const dayStart = startOfDay(day).getTime();
  const sorted = [...items].sort((a, b) => a.startsAt.localeCompare(b.startsAt));
  const placed: Placed<T>[] = [];
  let cluster: Placed<T>[] = [];
  let laneEnds: number[] = [];
  let clusterEnd = -Infinity;

  const closeCluster = () => {
    for (const p of cluster) {
      p.lanes = laneEnds.length;
    }
    cluster = [];
    laneEnds = [];
  };

  for (const item of sorted) {
    const start = (Date.parse(item.startsAt) - dayStart) / 60_000;
    const end = (Date.parse(item.endsAt) - dayStart) / 60_000;
    if (start >= clusterEnd) {
      closeCluster();
    }
    let lane = laneEnds.findIndex((laneEnd) => laneEnd <= start);
    if (lane === -1) {
      lane = laneEnds.length;
      laneEnds.push(end);
    } else {
      laneEnds[lane] = end;
    }
    clusterEnd = Math.max(clusterEnd, end);
    const top = Math.max(0, start - range.start) * pxPerMinute;
    const bottom = Math.min(range.end, end) - range.start;
    const entry: Placed<T> = {
      item,
      top,
      height: Math.max(18, bottom * pxPerMinute - top),
      lane,
      lanes: 1,
    };
    cluster.push(entry);
    placed.push(entry);
  }
  closeCluster();
  return placed;
}
