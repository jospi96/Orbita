import { OfferLineResponse, OfferResponse } from '@core/api/generated/models';
import { formatNumber } from '@shared/util/format';

export type WorkUnit = OfferLineResponse['unit'];
type OfferStatus = OfferResponse['status'];

export const UNITS: readonly { code: WorkUnit; label: string }[] = [
  { code: 'DAY', label: 'Giornate' },
  { code: 'HOUR', label: 'Ore' },
  { code: 'MONTH', label: 'Canone mensile' },
  { code: 'FIXED', label: 'A corpo' },
];

const QUANTITY_LABELS: Record<WorkUnit, string> = {
  DAY: 'giornate',
  HOUR: 'ore',
  MONTH: 'mesi',
  FIXED: 'a corpo',
};

const ONE_LABELS: Record<WorkUnit, string> = {
  DAY: 'giornata',
  HOUR: 'ora',
  MONTH: 'mese',
  FIXED: 'a corpo',
};

/** Quantità in parole: "20 giornate", o solo "a corpo" quando è una. */
export function quantityLabel(line: { unit: WorkUnit; quantity: number }): string {
  if (line.unit === 'FIXED' && line.quantity === 1) {
    return ONE_LABELS.FIXED;
  }
  const labels = line.quantity === 1 ? ONE_LABELS : QUANTITY_LABELS;
  return `${formatNumber(line.quantity)} ${labels[line.unit]}`;
}

export const OFFER_STATUS_LABELS: Record<OfferStatus, string> = {
  DRAFT: 'Bozza',
  SENT: 'Inviata',
  ACCEPTED: 'Accettata',
  DECLINED: 'Rifiutata',
  CANCELLED: 'Annullata',
};

const OFFER_BADGES: Record<OfferStatus, string> = {
  DRAFT: 'badge',
  SENT: 'badge badge--warning',
  ACCEPTED: 'badge badge--success',
  DECLINED: 'badge badge--danger',
  CANCELLED: 'badge',
};

/** "Scaduta" non è uno stato: dipende dalla data di validità. */
export function offerLabel(offer: { status: OfferStatus; expired: boolean }): string {
  return offer.expired ? 'Scaduta' : OFFER_STATUS_LABELS[offer.status];
}

export function offerBadge(offer: { status: OfferStatus; expired: boolean }): string {
  return offer.expired ? 'badge badge--danger' : OFFER_BADGES[offer.status];
}

/** Testo facoltativo di un campo: vuoto diventa assente. */
export function optional(value: string | null | undefined): string | undefined {
  return value?.trim() || undefined;
}
