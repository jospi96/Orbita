import { isoDay } from '@shared/util/format';

/** Fino a metà mese di solito si lavora ancora sul mese prima. */
const LAST_DAY_FOR_PREVIOUS_MONTH = 15;

/** `aaaa-mm` del mese da proporre in un giorno. */
export function monthToClose(today: Date): string {
  const back = today.getDate() <= LAST_DAY_FOR_PREVIOUS_MONTH ? 1 : 0;
  return isoDay(new Date(today.getFullYear(), today.getMonth() - back, 1)).slice(0, 7);
}
