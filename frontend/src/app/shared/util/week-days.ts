import { WorkShiftResponse } from '@core/api/generated/models';

/** Giorno della settimana come lo scrive il backend (java.time.DayOfWeek). */
export type DayOfWeek = WorkShiftResponse['dayOfWeek'];

/** Giorni da lunedi' a domenica con l'etichetta italiana. */
export const WEEK_DAYS: readonly { code: DayOfWeek; label: string }[] = [
  { code: 'MONDAY', label: 'Lunedì' },
  { code: 'TUESDAY', label: 'Martedì' },
  { code: 'WEDNESDAY', label: 'Mercoledì' },
  { code: 'THURSDAY', label: 'Giovedì' },
  { code: 'FRIDAY', label: 'Venerdì' },
  { code: 'SATURDAY', label: 'Sabato' },
  { code: 'SUNDAY', label: 'Domenica' },
];

/** Etichetta italiana per codice del giorno. */
export const DAY_LABELS: Record<DayOfWeek, string> = Object.fromEntries(
  WEEK_DAYS.map((d) => [d.code, d.label]),
) as Record<DayOfWeek, string>;

/** Giorno della settimana di una data locale, nella codifica del backend. */
export function dayOfWeek(date: Date): DayOfWeek {
  return WEEK_DAYS[(date.getDay() + 6) % 7].code;
}

/** "09:00:00" o "09:00" diventano "09:00". */
export function shortTime(value: string): string {
  return value.slice(0, 5);
}

/** Minuti dalla mezzanotte di un orario "HH:mm[:ss]". */
export function minutesOf(value: string): number {
  const [h, m] = value.split(':').map(Number);
  return h * 60 + m;
}
