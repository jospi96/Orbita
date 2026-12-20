import { MovementResponse, PurchaseOrderResponse } from '@core/api/generated/models';

export const MOVEMENT_TYPE_LABELS: Record<MovementResponse['type'], string> = {
  RECEIPT: 'Carico',
  SALE: 'Vendita',
  RETURN: 'Reso',
  ADJUSTMENT: 'Rettifica',
  TRANSFER_OUT: 'Trasferimento in uscita',
  TRANSFER_IN: 'Trasferimento in entrata',
};

export const PURCHASE_ORDER_STATUS_LABELS: Record<PurchaseOrderResponse['status'], string> = {
  DRAFT: 'Bozza',
  SENT: 'Inviato',
  PARTIAL: 'Arrivato in parte',
  RECEIVED: 'Arrivato',
  CANCELLED: 'Annullato',
};
