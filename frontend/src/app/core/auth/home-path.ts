import { AuthSession } from './auth-session';
import { Permission } from './auth.models';

/** Permessi dell'agenda: li ha solo un'azienda con il modulo Agenda attivo. */
export const AGENDA_PERMISSIONS: readonly Permission[] = [
  'AGENDA_VIEW_ALL',
  'AGENDA_EDIT_ALL',
  'AGENDA_EDIT_OWN',
];

/** Sezione E-commerce: catalogo (prodotti ed estensioni), negozio online, fatturazione, report, marketing e integrazioni. */
export const CATALOG_PERMISSIONS: readonly Permission[] = ['PRODUCTS_MANAGE', 'EXTENSIONS_MANAGE'];
/** Schede del negozio online: ognuna ha il suo permesso, ne basta uno per aprire la pagina. */
export const SHOP_PERMISSIONS: readonly Permission[] = [
  'ORDERS_MANAGE',
  'QUOTES_MANAGE',
  'DISCOUNTS_MANAGE',
  'STOREFRONT_MANAGE',
];
export const ECOMMERCE_PERMISSIONS: readonly Permission[] = [
  ...CATALOG_PERMISSIONS,
  ...SHOP_PERMISSIONS,
  'INVOICES_READ',
  'REPORTS_VIEW',
  'MARKETING_MANAGE',
  'INTEGRATIONS_MANAGE',
];

export const CONSULTING_PERMISSIONS: readonly Permission[] = [
  'CONSULTING_MANAGE',
  'CONSULTING_LEAD',
  'CONSULTING_BILLING',
];

/**
 * Vero per chi lavora sulla vendita. Il catalogo da solo non basta: chi usa Gestione personale lo ha
 * per descrivere le dotazioni, anche senza negozio.
 */
export function worksOnSales(session: Pick<AuthSession, 'can'>): boolean {
  return ECOMMERCE_PERMISSIONS.some((p) => p !== 'PRODUCTS_MANAGE' && session.can(p));
}

/**
 * Vero per chi fattura solo le prestazioni della Consulenza: in un'azienda senza negozio non servono
 * ordini, corrispettivi e catalogo.
 */
export function billsServicesOnly(session: Pick<AuthSession, 'can'>): boolean {
  return (
    session.can('CONSULTING_BILLING') &&
    !ECOMMERCE_PERMISSIONS.some(
      (p) => p !== 'INVOICES_READ' && p !== 'PRODUCTS_MANAGE' && session.can(p),
    )
  );
}
/** Area personale: ore, ferie, permessi e dotazioni di chi ha fatto l'accesso. */
export const AREA_PERMISSIONS: readonly Permission[] = [
  'TIMESHEET_OWN',
  'ABSENCES_OWN',
  'EXPENSES_OWN',
  'EQUIPMENT_OWN',
  'PAYSLIPS_OWN',
];
/** Persone, oppure solo i rimborsi delle note spese. */
export const PERSONNEL_PERMISSIONS: readonly Permission[] = ['PERSONNEL_MANAGE', 'EXPENSES_MANAGE'];
/** Ore, assenze e richieste a cui rispondere. */
export const APPROVAL_PERMISSIONS: readonly Permission[] = [
  'TEAM_APPROVE',
  'PERSONNEL_MANAGE',
  'EQUIPMENT_AUTHORIZE',
];

/** Prima pagina della sezione E-commerce che l'utente puo' aprire: negozio, catalogo, fatturazione, report, marketing o integrazioni. */
export function ecommerceHome(session: AuthSession): string {
  if (session.canAny(SHOP_PERMISSIONS)) {
    return '/ecommerce/negozio';
  }
  if (session.canAny(CATALOG_PERMISSIONS)) {
    return '/ecommerce/catalogo';
  }
  if (session.can('INVOICES_READ')) {
    return '/ecommerce/fatturazione';
  }
  if (session.can('REPORTS_VIEW')) {
    return '/ecommerce/report';
  }
  return session.can('MARKETING_MANAGE') ? '/ecommerce/marketing' : '/ecommerce/integrazioni';
}

/**
 * Pagina iniziale secondo i moduli dell'azienda: l'agenda per chi ce l'ha, altrimenti catalogo o
 * magazzino (sezione E-commerce). Chi non ha fatto l'accesso vede la prenotazione online.
 */
export function homePath(session: AuthSession): string {
  if (!session.loggedIn()) {
    return '/prenota';
  }
  if (session.superAdmin() || session.canAny(AGENDA_PERMISSIONS)) {
    return '/agenda';
  }
  if (billsServicesOnly(session)) {
    return '/consulenza';
  }
  if (worksOnSales(session)) {
    return ecommerceHome(session);
  }
  if (session.canAny(CONSULTING_PERMISSIONS)) {
    return '/consulenza';
  }
  if (session.canAny(PERSONNEL_PERMISSIONS)) {
    return '/personale';
  }
  if (session.can('PRODUCTS_MANAGE')) {
    return '/ecommerce/catalogo';
  }
  if (session.can('INVENTORY_MANAGE')) {
    return '/magazzino';
  }
  if (session.can('EQUIPMENT_MANAGE')) {
    return '/dotazioni';
  }
  if (canManageSalon(session)) {
    return '/gestione';
  }
  if (session.can('SUPPORT_MANAGE')) {
    return '/assistenza';
  }
  if (session.can('USERS_MANAGE')) {
    return '/utenti';
  }
  return session.canAny(AREA_PERMISSIONS) ? '/area' : '/account';
}

/** Permessi della gestione salone (servizi, staff, orari): esistono solo con il modulo Agenda. */
const SALON_PERMISSIONS: readonly Permission[] = [
  'CATALOG_CONFIGURE',
  'STAFF_MANAGE',
  'LOCATIONS_CONFIGURE',
];

export function canManageSalon(session: AuthSession): boolean {
  return session.superAdmin() || session.canAny(SALON_PERMISSIONS);
}
