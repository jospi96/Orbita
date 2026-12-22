import { DocumentResponse } from '@core/api/generated/models';

export const DOCUMENT_TYPE_LABELS: Record<DocumentResponse['type'], string> = {
  INVOICE: 'Fattura',
  CREDIT_NOTE: 'Nota di credito',
};

export const SDI_STATUS_LABELS: Record<DocumentResponse['sdiStatus'], string> = {
  READY: 'Da inviare',
  SENT: 'Inviata',
  DELIVERED: 'Consegnata',
  UNDELIVERED: 'Non recapitata',
  REJECTED: 'Scartata',
};
