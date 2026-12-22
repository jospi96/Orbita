import { TenantResponse } from '@core/api/generated/models';

/** Codici dei moduli attivabili su un salone. */
export type ModuleCode = TenantResponse['modules'][number];

/** Moduli nell'ordine in cui compaiono nelle impostazioni. */
export const MODULES: readonly { code: ModuleCode; label: string }[] = [
  { code: 'AGENDA', label: 'Agenda' },
  { code: 'CASSA', label: 'Cassa' },
  { code: 'MARKETING', label: 'Marketing' },
  { code: 'ECOMMERCE', label: 'E-commerce' },
  { code: 'PERSONNEL', label: 'Gestione personale' },
  { code: 'CONSULTING', label: 'Consulenza' },
];

/** Nome italiano di ogni settore. */
export const SECTOR_LABELS: Record<TenantResponse['sector'], string> = {
  HAIRDRESSER: 'Parrucchiere',
  MECHANIC: 'Officina',
  RETAIL: 'Commercio',
  CONSULTING: 'Consulenza',
};
