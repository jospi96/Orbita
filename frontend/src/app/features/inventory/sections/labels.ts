import { MovementResponse } from '@core/api/generated/models';

export const MOVEMENT_TYPE_LABELS: Record<MovementResponse['type'], string> = {
  RECEIPT: 'Carico',
  SALE: 'Vendita',
  RETURN: 'Reso',
  ADJUSTMENT: 'Rettifica',
  TRANSFER_OUT: 'Trasferimento in uscita',
  TRANSFER_IN: 'Trasferimento in entrata',
};
