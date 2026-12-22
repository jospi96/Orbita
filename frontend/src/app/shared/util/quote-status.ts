import { QuoteSummaryResponse } from '@core/api/generated/models';

type Status = QuoteSummaryResponse['status'];

export const QUOTE_STATUS_LABELS: Record<Status, string> = {
  DRAFT: 'Bozza',
  SENT: 'Inviato',
  ACCEPTED: 'Accettato, da pagare',
  ORDERED: 'Acquistato',
  CANCELLED: 'Annullato',
};

const BADGES: Record<Status, string> = {
  DRAFT: 'badge',
  SENT: 'badge badge--warning',
  ACCEPTED: 'badge badge--success',
  ORDERED: 'badge badge--success',
  CANCELLED: 'badge badge--danger',
};

/** "Scaduto" non è uno stato: dipende dalla data di validità. */
export function quoteLabel(quote: { status: Status; expired: boolean }): string {
  return quote.expired ? 'Scaduto' : QUOTE_STATUS_LABELS[quote.status];
}

export function quoteBadge(quote: { status: Status; expired: boolean }): string {
  return quote.expired ? 'badge badge--danger' : BADGES[quote.status];
}
