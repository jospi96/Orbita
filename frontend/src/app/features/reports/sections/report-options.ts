import { ReportScheduleRequest, ReportTable } from '@core/api/generated/models';

export type ReportType = ReportTable['type'];
export type Granularity = 'DAY' | 'WEEK' | 'MONTH';

/** Che cosa delimita il report: un periodo, la situazione di oggi o un numero di giorni. */
export type ReportScope = 'period' | 'now' | 'days';

export interface ReportOption {
  type: ReportType;
  label: string;
  scope: ReportScope;
  /** Solo con scope "days": testo del campo e valore di partenza. */
  days?: { label: string; value: number };
}

export const REPORT_GROUPS: { label: string; reports: ReportOption[] }[] = [
  {
    label: 'Vendite',
    reports: [
      { type: 'SALES_BY_PERIOD', label: 'Vendite per periodo', scope: 'period' },
      { type: 'SALES_BY_PRODUCT', label: 'Vendite per prodotto', scope: 'period' },
      { type: 'SALES_BY_CATEGORY', label: 'Vendite per categoria', scope: 'period' },
      { type: 'SALES_BY_BRAND', label: 'Vendite per marchio', scope: 'period' },
      { type: 'SALES_BY_CHANNEL', label: 'Vendite per canale', scope: 'period' },
      { type: 'SALES_BY_COUNTRY', label: 'Vendite per paese', scope: 'period' },
    ],
  },
  {
    label: 'Margini',
    reports: [
      { type: 'MARGIN_BY_PRODUCT', label: 'Margini per prodotto', scope: 'period' },
      { type: 'MARGIN_BY_ORDER', label: 'Margini per ordine', scope: 'period' },
    ],
  },
  {
    label: 'Magazzino',
    reports: [
      { type: 'STOCK_VALUE', label: 'Valore del magazzino', scope: 'now' },
      {
        type: 'STALE_PRODUCTS',
        label: 'Prodotti fermi',
        scope: 'days',
        days: { label: 'Senza vendite da almeno (giorni)', value: 90 },
      },
      { type: 'LOW_STOCK', label: 'Prodotti sotto scorta', scope: 'now' },
      {
        type: 'EXPIRING_LOTS',
        label: 'Lotti in scadenza',
        scope: 'days',
        days: { label: 'Scadono entro (giorni)', value: 30 },
      },
    ],
  },
];

export const REPORT_OPTIONS: ReportOption[] = REPORT_GROUPS.flatMap((g) => g.reports);

export const FREQUENCY_LABELS: Record<ReportScheduleRequest['frequency'], string> = {
  DAILY: 'Ogni giorno',
  WEEKLY: 'Ogni lunedì',
  MONTHLY: 'Il primo del mese',
};

export const FORMAT_LABELS: Record<ReportScheduleRequest['format'], string> = {
  XLSX: 'Excel',
  CSV: 'CSV',
};
