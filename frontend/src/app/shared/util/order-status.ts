import { OrderResponse } from '@core/api/generated/models';

/** Nomi degli stati d'ordine, per il cliente e per il back office. */
export const ORDER_STATUS_LABELS: Record<OrderResponse['status'], string> = {
  PENDING_PAYMENT: 'In attesa di pagamento',
  PAID: 'Pagato',
  PROCESSING: 'In preparazione',
  SHIPPED: 'Spedito',
  READY_FOR_PICKUP: 'Pronto per il ritiro',
  DELIVERED: 'Consegnato',
  CANCELLED: 'Annullato',
  REFUNDED: 'Rimborsato',
};
