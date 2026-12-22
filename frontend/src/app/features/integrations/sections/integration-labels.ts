import {
  ApiKeyResponse,
  ListingResponse,
  SaleResponse,
  WebhookDeliveryResponse,
} from '@core/api/generated/models';

export type ApiScope = ApiKeyResponse['scopes'][number];
export type WebhookEvent = WebhookDeliveryResponse['event'];

export const SCOPE_LABELS: Record<ApiScope, string> = {
  PRODUCTS_READ: 'Leggere i prodotti',
  PRODUCTS_WRITE: 'Cambiare prezzi e varianti',
  STOCK_READ: 'Leggere le giacenze',
  STOCK_WRITE: 'Aggiornare le giacenze',
  ORDERS_READ: 'Leggere gli ordini, con i dati dei clienti',
  ORDERS_WRITE: 'Segnare le spedizioni',
};

export const EVENT_LABELS: Record<WebhookEvent, string> = {
  ORDER_PLACED: 'Ordine ricevuto',
  ORDER_PAID: 'Ordine pagato',
  ORDER_SHIPPED: 'Ordine spedito',
  ORDER_CANCELLED: 'Ordine annullato',
  ORDER_REFUNDED: 'Ordine rimborsato',
  PRODUCT_CHANGED: 'Prodotto cambiato',
  STOCK_CHANGED: 'Giacenza cambiata',
  PING: 'Messaggio di prova',
};

export const DELIVERY_STATUS_LABELS: Record<WebhookDeliveryResponse['status'], string> = {
  PENDING: 'In attesa',
  DELIVERED: 'Consegnato',
  FAILED: 'Non riuscito',
};

export const LISTING_STATUS_LABELS: Record<ListingResponse['status'], string> = {
  PENDING: 'Da pubblicare',
  PUBLISHED: 'Pubblicato',
  ERROR: 'Rifiutato',
};

export const SALE_STATUS_LABELS: Record<SaleResponse['status'], string> = {
  APPLIED: 'Scaricata dal magazzino',
  PROBLEM: 'Da controllare',
  CANCELLED: 'Annullata',
};
