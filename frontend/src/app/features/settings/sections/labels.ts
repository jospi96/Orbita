import { TenantResponse } from '@core/api/generated/models';

export type ModuleCode = TenantResponse['modules'][number];

export const MODULES: readonly { code: ModuleCode; label: string }[] = [
  { code: 'AGENDA', label: 'Agenda' },
  { code: 'CASSA', label: 'Cassa' },
  { code: 'MARKETING', label: 'Marketing' },
  { code: 'ECOMMERCE', label: 'E-commerce' },
];

export const SECTOR_LABELS: Record<TenantResponse['sector'], string> = {
  HAIRDRESSER: 'Parrucchiere',
  MECHANIC: 'Officina',
};
