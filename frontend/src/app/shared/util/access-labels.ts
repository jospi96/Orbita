import { Permission, SystemRole } from '@core/auth/auth.models';

export type PermissionArea =
  | 'Agenda e salone'
  | 'Negozio online'
  | 'Clienti'
  | 'Catalogo e magazzino'
  | 'Contabilità'
  | 'Personale'
  | 'Consulenza'
  | 'Amministrazione';

/** Aree nell'ordine in cui compaiono nella scelta dei permessi. */
export const PERMISSION_AREAS: readonly PermissionArea[] = [
  'Agenda e salone',
  'Negozio online',
  'Clienti',
  'Catalogo e magazzino',
  'Contabilità',
  'Personale',
  'Consulenza',
  'Amministrazione',
];

/** Testi di ogni permesso. Un permesso nuovo del backend non compila finché non ha qui la sua voce. */
export const PERMISSION_LABELS: Record<
  Permission,
  { area: PermissionArea; label: string; hint: string }
> = {
  AGENDA_VIEW_ALL: {
    area: 'Agenda e salone',
    label: 'Vedere tutta l’agenda',
    hint: 'Appuntamenti di tutti gli operatori.',
  },
  AGENDA_EDIT_ALL: {
    area: 'Agenda e salone',
    label: 'Modificare tutta l’agenda',
    hint: 'Creare, spostare e disdire gli appuntamenti di tutti.',
  },
  AGENDA_EDIT_OWN: {
    area: 'Agenda e salone',
    label: 'Solo la propria agenda',
    hint: 'Vedere e modificare i propri appuntamenti. L’account va collegato a un operatore.',
  },
  BOOKING_REJECT: {
    area: 'Agenda e salone',
    label: 'Rifiutare le prenotazioni online',
    hint: 'Entro il tempo previsto dal salone.',
  },
  BOOKING_FORCE: {
    area: 'Agenda e salone',
    label: 'Forzare gli orari',
    hint: 'Prenotare anche fuori dagli orari liberi.',
  },
  CATALOG_CONFIGURE: {
    area: 'Agenda e salone',
    label: 'Servizi e competenze',
    hint: 'Listino dei servizi, categorie e competenze.',
  },
  STAFF_MANAGE: {
    area: 'Agenda e salone',
    label: 'Operatori e turni',
    hint: 'Operatori, competenze e orari di lavoro.',
  },
  BOOKING_RULES_CONFIGURE: {
    area: 'Agenda e salone',
    label: 'Regole di prenotazione',
    hint: 'Non ancora in uso.',
  },
  ABSENCES_MANAGE: {
    area: 'Agenda e salone',
    label: 'Gestire le assenze',
    hint: 'Non ancora in uso.',
  },
  ABSENCES_REQUEST: {
    area: 'Agenda e salone',
    label: 'Chiedere assenze',
    hint: 'Non ancora in uso.',
  },
  CUSTOMERS_MANAGE: {
    area: 'Agenda e salone',
    label: 'Gestire i clienti',
    hint: 'Non ancora in uso.',
  },
  CUSTOMERS_READ: {
    area: 'Agenda e salone',
    label: 'Vedere i clienti',
    hint: 'Non ancora in uso.',
  },
  ORDERS_MANAGE: {
    area: 'Negozio online',
    label: 'Ordini e resi',
    hint: 'Evasione, spedizioni, pagamenti, resi e rimborsi.',
  },
  QUOTES_MANAGE: {
    area: 'Negozio online',
    label: 'Preventivi',
    hint: 'Creare e inviare preventivi con il link di acquisto.',
  },
  DISCOUNTS_MANAGE: {
    area: 'Negozio online',
    label: 'Sconti',
    hint: 'Codici sconto e promozioni.',
  },
  STOREFRONT_MANAGE: {
    area: 'Negozio online',
    label: 'Configurazione del negozio',
    hint: 'Insegne, menu, spedizioni, ritiro, recensioni, stati degli ordini e IVA.',
  },
  MARKETING_MANAGE: {
    area: 'Negozio online',
    label: 'Marketing',
    hint: 'Newsletter, iscritti e promemoria dei carrelli abbandonati.',
  },
  INTEGRATIONS_MANAGE: {
    area: 'Negozio online',
    label: 'Integrazioni',
    hint: 'Marketplace, webhook e chiavi API, che danno accesso a prodotti, giacenze e ordini.',
  },
  EXTENSIONS_MANAGE: {
    area: 'Negozio online',
    label: 'Estensioni',
    hint: 'Pagamenti online e altri servizi collegati, con le loro chiavi.',
  },
  PRODUCTS_MANAGE: {
    area: 'Catalogo e magazzino',
    label: 'Catalogo prodotti',
    hint: 'Prodotti, prezzi, categorie, marchi e importazione.',
  },
  INVENTORY_MANAGE: {
    area: 'Catalogo e magazzino',
    label: 'Magazzino e fornitori',
    hint: 'Giacenze, movimenti, riordino e ordini ai fornitori.',
  },
  INVOICES_READ: {
    area: 'Contabilità',
    label: 'Vedere le fatture',
    hint: 'Consultare ed esportare fatture e corrispettivi.',
  },
  INVOICES_MANAGE: {
    area: 'Contabilità',
    label: 'Gestire la fatturazione',
    hint: 'Emettere e inviare fatture, dati fiscali e sezionali.',
  },
  REPORTS_VIEW: {
    area: 'Contabilità',
    label: 'Report e statistiche',
    hint: 'Vendite, margini, esportazioni e invii programmati.',
  },
  PERSONNEL_MANAGE: {
    area: 'Personale',
    label: 'Persone',
    hint: 'Schede di dipendenti ed esterni, senza stipendi.',
  },
  SALARIES_MANAGE: {
    area: 'Personale',
    label: 'Contratti e stipendi',
    hint: 'Stipendi, costo del lavoro e contratti nazionali.',
  },
  PAYROLL_MANAGE: {
    area: 'Personale',
    label: 'Cedolini',
    hint: 'Calcolare i cedolini e cambiarne regole, voci di paga e dati fiscali.',
  },
  ABSENCES_OWN: {
    area: 'Personale',
    label: 'Le proprie ferie e permessi',
    hint: 'Vedere il proprio saldo, chiedere ferie e permessi, comunicare una malattia.',
  },
  PAYSLIPS_OWN: {
    area: 'Personale',
    label: 'I propri cedolini',
    hint: 'Vedere e scaricare i propri cedolini dopo la pubblicazione.',
  },
  TEAM_APPROVE: {
    area: 'Personale',
    label: 'Approvazioni del gruppo',
    hint: 'Rispondere a ore, assenze, note spese e richieste di hardware e licenze di chi dipende da sé.',
  },
  EXPENSES_OWN: {
    area: 'Personale',
    label: 'Le proprie note spese',
    hint: 'Scrivere trasferte e note spese, con le ricevute, e mandarle al responsabile.',
  },
  EXPENSES_MANAGE: {
    area: 'Personale',
    label: 'Rimborso delle note spese',
    hint: 'Segnare i rimborsi delle note approvate e decidere indennità e chilometri.',
  },
  EQUIPMENT_OWN: {
    area: 'Personale',
    label: 'Le proprie dotazioni',
    hint: 'Chiedere hardware e licenze e vedere quello che si ha in uso.',
  },
  EQUIPMENT_MANAGE: {
    area: 'Personale',
    label: 'Consegna delle dotazioni',
    hint: 'Consegnare e ritirare hardware e licenze, gestire posti e rinnovi.',
  },
  EQUIPMENT_AUTHORIZE: {
    area: 'Personale',
    label: 'Secondo via libera alle spese',
    hint: 'Rispondere alle richieste sopra il limite di spesa e cambiare il limite.',
  },
  CONSULTING_MANAGE: {
    area: 'Consulenza',
    label: 'Clienti, offerte e commesse',
    hint: 'Aziende clienti, offerte, commesse e tariffe, senza stipendi.',
  },
  CONSULTING_LEAD: {
    area: 'Consulenza',
    label: 'Offerte e commesse del gruppo',
    hint: 'Solo offerte e commesse seguite o svolte dal proprio gruppo.',
  },
  CONSULTING_BILLING: {
    area: 'Consulenza',
    label: 'Fatture dalle ore approvate',
    hint: 'Proposte di fattura con le tariffe, emissione, storno e conferma delle ore dai clienti.',
  },
  TIMESHEET_OWN: {
    area: 'Consulenza',
    label: 'Le proprie ore',
    hint: 'Scrivere le ore sulle commesse assegnate e mandarle al responsabile.',
  },
  SUPPORT_MANAGE: {
    area: 'Clienti',
    label: 'Assistenza ai clienti',
    hint: 'Leggere le richieste di assistenza e rispondere.',
  },
  LOCATIONS_CONFIGURE: {
    area: 'Agenda e salone',
    label: 'Sedi e orari',
    hint: 'Sedi dell’azienda e orari di apertura.',
  },
  USERS_MANAGE: {
    area: 'Amministrazione',
    label: 'Utenti e profili',
    hint: 'Gestire gli utenti e vedere il registro attività.',
  },
};

/** Nome e descrizione dei profili predefiniti. */
export const ROLE_LABELS: Record<SystemRole, { label: string; hint: string }> = {
  ADMIN: { label: 'Amministratore', hint: 'Tutte le funzioni, compresi utenti e profili.' },
  MANAGER: { label: 'Manager', hint: 'Tutte le funzioni tranne utenti, profili e stipendi.' },
  OPERATOR: { label: 'Operatore', hint: 'La propria agenda e l’assistenza ai clienti.' },
  RECEPTIONIST: {
    label: 'Reception',
    hint: 'Agenda di tutto il salone e assistenza, senza configurazione.',
  },
  SHOP_MANAGER: {
    label: 'Responsabile negozio',
    hint: 'Negozio, catalogo, magazzino, report e assistenza.',
  },
  ORDER_CLERK: { label: 'Addetto ordini', hint: 'Ordini, resi, preventivi e assistenza.' },
  WAREHOUSE_KEEPER: { label: 'Magazziniere', hint: 'Giacenze, movimenti, fornitori e dotazioni.' },
  ACCOUNTANT: { label: 'Contabile', hint: 'Fatture, corrispettivi, rimborsi e report.' },
  HUMAN_RESOURCES: { label: 'Risorse umane', hint: 'Persone, contratti e stipendi.' },
  PROJECT_LEAD: {
    label: 'Responsabile di commessa',
    hint: 'Offerte, commesse e approvazioni del proprio gruppo, senza stipendi.',
  },
  CONSULTANT: {
    label: 'Consulente',
    hint: 'Solo la propria area: ore, ferie, note spese e dotazioni.',
  },
};

/** Nomi dei profili di un utente, predefiniti e personalizzati, per gli elenchi. */
export function accessNames(roles: readonly SystemRole[], profiles: readonly string[]): string[] {
  const known = Object.keys(ROLE_LABELS) as SystemRole[];
  return [...known.filter((r) => roles.includes(r)).map((r) => ROLE_LABELS[r].label), ...profiles];
}
