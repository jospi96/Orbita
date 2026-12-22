import { CampaignResponse, ContactResponse } from '@core/api/generated/models';

export const CAMPAIGN_STATUS_LABELS: Record<CampaignResponse['status'], string> = {
  DRAFT: 'Bozza',
  SCHEDULED: 'Programmata',
  SENDING: 'In invio',
  SENT: 'Inviata',
  CANCELLED: 'Fermata',
};

export const NEWSLETTER_STATUS_LABELS: Record<ContactResponse['newsletter'], string> = {
  NONE: 'Mai iscritto',
  PENDING: 'Da confermare',
  SUBSCRIBED: 'Iscritto',
  UNSUBSCRIBED: 'Disiscritto',
};

export const SOURCE_LABELS: Record<ContactResponse['source'], string> = {
  FOOTER: 'Fondo pagina del negozio',
  CHECKOUT: 'Checkout',
  MANUAL: 'Aggiunto da voi',
  CART: 'Carrello abbandonato',
};
