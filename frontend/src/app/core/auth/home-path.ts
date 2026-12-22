import { AuthSession } from './auth-session';
import { Permission } from './auth.models';

/** Permessi dell'agenda: li ha solo un'azienda con il modulo Agenda attivo. */
export const AGENDA_PERMISSIONS: readonly Permission[] = [
  'AGENDA_VIEW_ALL',
  'AGENDA_EDIT_ALL',
  'AGENDA_EDIT_OWN',
];

/** Sezione E-commerce: catalogo (prodotti ed estensioni), negozio online e fatturazione. */
export const CATALOG_PERMISSIONS: readonly Permission[] = ['PRODUCTS_MANAGE', 'EXTENSIONS_MANAGE'];
export const ECOMMERCE_PERMISSIONS: readonly Permission[] = [
  ...CATALOG_PERMISSIONS,
  'STOREFRONT_MANAGE',
  'INVOICES_READ',
];

/** Prima pagina della sezione E-commerce che l'utente puo' aprire: negozio, catalogo o fatturazione. */
export function ecommerceHome(session: AuthSession): string {
  if (session.can('STOREFRONT_MANAGE')) {
    return '/ecommerce/negozio';
  }
  return session.canAny(CATALOG_PERMISSIONS) ? '/ecommerce/catalogo' : '/ecommerce/fatturazione';
}

/**
 * Pagina iniziale secondo i moduli dell'azienda: l'agenda per chi ce l'ha, altrimenti catalogo o
 * magazzino (sezione E-commerce). Chi non ha fatto l'accesso vede la prenotazione online. Il super
 * admin senza un salone scelto parte dalle impostazioni della piattaforma: le altre pagine lavorano
 * su un salone o un negozio.
 */
export function homePath(session: AuthSession, tenantChosen = true): string {
  if (!session.loggedIn()) {
    return '/prenota';
  }
  if (session.superAdmin() && !tenantChosen) {
    return '/impostazioni';
  }
  if (session.superAdmin() || session.canAny(AGENDA_PERMISSIONS)) {
    return '/agenda';
  }
  if (session.canAny(ECOMMERCE_PERMISSIONS)) {
    return ecommerceHome(session);
  }
  if (session.can('INVENTORY_MANAGE')) {
    return '/magazzino';
  }
  return canManageSalon(session) ? '/gestione' : '/prenota';
}

/**
 * Gestione salone (servizi, staff, orari): serve l'agenda. LOCATIONS_CONFIGURE da solo non basta,
 * perche' lo ha anche l'amministratore di un negozio.
 */
export function canManageSalon(session: AuthSession): boolean {
  return (
    session.superAdmin() ||
    (session.canAny(AGENDA_PERMISSIONS) &&
      session.canAny(['CATALOG_CONFIGURE', 'STAFF_MANAGE', 'LOCATIONS_CONFIGURE']))
  );
}
