import { ProductResponse } from '@core/api/generated/models';

export const PRODUCT_TYPE_LABELS: Record<ProductResponse['type'], string> = {
  PHYSICAL: 'Fisico',
  VIRTUAL: 'Virtuale',
};

export const PRODUCT_STATUS_LABELS: Record<ProductResponse['status'], string> = {
  DRAFT: 'Bozza',
  LOCAL: 'In vendita localmente',
  PUBLISHED: 'Pubblicato online',
};
