/** Importi e date come li scrive il back office, in italiano: "1.486,14 €". */
export function formatMoney(amount: number, currency = 'EUR', maximumFractionDigits = 2): string {
  return new Intl.NumberFormat('it', {
    style: 'currency',
    currency,
    // In italiano il punto delle migliaia di solito manca sotto 10.000: qui c'e' sempre.
    useGrouping: true,
    maximumFractionDigits,
  }).format(amount);
}

export function formatDateTime(iso: string): string {
  return new Intl.DateTimeFormat('it', { dateStyle: 'short', timeStyle: 'short' }).format(
    new Date(iso),
  );
}

/** Giorno senza orario (`aaaa-mm-gg`): si legge come data locale, non UTC. */
export function formatDate(isoDate: string): string {
  return new Intl.DateTimeFormat('it', { dateStyle: 'short' }).format(
    new Date(`${isoDate}T00:00:00`),
  );
}

/** Data locale come `aaaa-mm-gg`, il formato di `input type="date"` e delle API. */
export function isoDay(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** Numero con la virgola: "7,5". */
export function formatNumber(value: number): string {
  return new Intl.NumberFormat('it').format(value);
}

/** Mese di un giorno `aaaa-mm-gg`: "marzo 2027". */
export function formatMonth(isoDate: string): string {
  return new Intl.DateTimeFormat('it', { month: 'long', year: 'numeric' }).format(
    new Date(`${isoDate}T00:00:00`),
  );
}
