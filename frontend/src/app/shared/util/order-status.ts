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

/** Etichetta colorata dello stato: verde se concluso, ambra se si aspetta qualcosa, rosso se annullato. */
export const ORDER_STATUS_BADGES: Record<OrderResponse['status'], string> = {
  PENDING_PAYMENT: 'badge badge--warning',
  PAID: 'badge badge--success',
  PROCESSING: 'badge',
  SHIPPED: 'badge',
  READY_FOR_PICKUP: 'badge',
  DELIVERED: 'badge badge--success',
  CANCELLED: 'badge badge--danger',
  REFUNDED: 'badge',
};
