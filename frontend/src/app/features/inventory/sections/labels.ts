import {
  MovementResponse,
  OrderFormatColumnDto,
  PurchaseOrderResponse,
} from '@core/api/generated/models';

export const MOVEMENT_TYPE_LABELS: Record<MovementResponse['type'], string> = {
  RECEIPT: 'Carico',
  SALE: 'Vendita',
  RETURN: 'Reso',
  ADJUSTMENT: 'Rettifica',
  TRANSFER_OUT: 'Trasferimento in uscita',
  TRANSFER_IN: 'Trasferimento in entrata',
  ASSIGNMENT: 'Consegna a una persona',
  ASSIGNMENT_RETURN: 'Restituzione',
};

export const PURCHASE_ORDER_STATUS_LABELS: Record<PurchaseOrderResponse['status'], string> = {
  DRAFT: 'Bozza',
  SENT: 'Inviato',
  PARTIAL: 'Arrivato in parte',
  RECEIVED: 'Arrivato',
  CANCELLED: 'Annullato',
};

/** Campi del file d'ordine, nell'ordine in cui si propongono. */
export const ORDER_EXPORT_FIELD_LABELS: Record<OrderFormatColumnDto['field'], string> = {
  SUPPLIER_CODE: 'Codice fornitore',
  VARIANT_CODE: 'Codice articolo',
  BARCODE: 'Codice a barre',
  DESCRIPTION: 'Descrizione',
  QUANTITY: 'Quantità',
  UNIT_COST: 'Prezzo unitario',
  LINE_TOTAL: 'Totale riga',
  ORDER_NUMBER: 'Numero ordine',
  ORDER_DATE: 'Data ordine',
  EXPECTED_ON: 'Consegna prevista',
  WAREHOUSE: 'Magazzino di arrivo',
  NOTE: 'Note',
};

/** Intestazioni proposte, uguali a quelle del server. */
export const ORDER_EXPORT_DEFAULT_HEADERS: Record<OrderFormatColumnDto['field'], string> = {
  SUPPLIER_CODE: 'codice_fornitore',
  VARIANT_CODE: 'codice_articolo',
  BARCODE: 'codice_a_barre',
  DESCRIPTION: 'descrizione',
  QUANTITY: 'quantita',
  UNIT_COST: 'prezzo_unitario',
  LINE_TOTAL: 'totale_riga',
  ORDER_NUMBER: 'numero_ordine',
  ORDER_DATE: 'data_ordine',
  EXPECTED_ON: 'consegna_prevista',
  WAREHOUSE: 'magazzino',
  NOTE: 'note',
};
