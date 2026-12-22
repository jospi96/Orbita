import { OrderGapsResponse } from '@core/api/generated/models';

/** Cosa manca a un ordine arrivato da un marketplace, per chi lo deve completare. */
export const ORDER_GAP_LABELS: Record<OrderGapsResponse['missing'][number], string> = {
  CUSTOMER: 'nome del cliente',
  ADDRESS: 'indirizzo di consegna',
  PRICES: 'prezzi',
  PRODUCT: 'prodotto o aliquota IVA di un articolo',
  STOCK: 'scarico della merce dal magazzino',
};
