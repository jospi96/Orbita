import { formatDate, formatMoney } from '@shared/util/format';

/** Date dei periodi di validita' degli sconti: il giorno scelto vale dall'inizio alla fine, in ora locale. */

export function dayStart(day: string): string | null {
  return day ? new Date(`${day}T00:00:00`).toISOString() : null;
}

export function dayEnd(day: string): string | null {
  if (!day) {
    return null;
  }
  const next = new Date(`${day}T00:00:00`);
  next.setDate(next.getDate() + 1);
  return next.toISOString();
}

/** Il giorno (aaaa-mm-gg, ora locale) di un istante; per una fine, il giorno prima della mezzanotte. */
export function toDay(iso: string | null, end = false): string {
  if (!iso) {
    return '';
  }
  const date = new Date(iso);
  if (end) {
    date.setMilliseconds(date.getMilliseconds() - 1);
  }
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function period(startsAt: string | null, endsAt: string | null): string {
  const from = startsAt ? `dal ${formatDate(toDay(startsAt))}` : '';
  const to = endsAt ? `al ${formatDate(toDay(endsAt, true))}` : '';
  return [from, to].filter(Boolean).join(' ') || 'sempre';
}

export const DISCOUNT_TYPE_LABELS: Record<string, string> = {
  PERCENT: 'Percentuale',
  AMOUNT: 'Importo fisso (€)',
  FREE_SHIPPING: 'Spedizione gratuita',
};

export function discountValue(type: string | null, amount: number | null): string {
  if (type === 'FREE_SHIPPING') {
    return 'spedizione gratuita';
  }
  if (type === 'PERCENT') {
    return `−${amount ?? 0}%`;
  }
  return `−${formatMoney(amount ?? 0)}`;
}
