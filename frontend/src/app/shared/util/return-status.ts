import { ShopReturnResponse } from '@core/api/generated/models';

/** Nomi degli stati di un reso, per il cliente e per il back office. */
export const RETURN_STATUS_LABELS: Record<ShopReturnResponse['status'], string> = {
  REQUESTED: 'Richiesto',
  APPROVED: 'Approvato',
  REJECTED: 'Rifiutato',
  RECEIVED: 'Merce rientrata',
  REFUNDED: 'Rimborsato',
};
