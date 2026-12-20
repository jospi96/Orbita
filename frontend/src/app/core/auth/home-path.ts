import { AuthSession } from './auth-session';
import { Permission } from './auth.models';

/** Permessi dell'agenda: li ha solo un'azienda con il modulo Agenda attivo. */
export const AGENDA_PERMISSIONS: readonly Permission[] = [
  'AGENDA_VIEW_ALL',
  'AGENDA_EDIT_ALL',
  'AGENDA_EDIT_OWN',
];

/**
 * Pagina iniziale secondo i moduli dell'azienda: l'agenda per chi ce l'ha, altrimenti catalogo o
 * magazzino. Chi non ha fatto l'accesso vede la prenotazione online.
 */
export function homePath(session: AuthSession): string {
  if (!session.loggedIn()) {
    return '/prenota';
  }
  if (session.superAdmin() || session.canAny(AGENDA_PERMISSIONS)) {
    return '/agenda';
  }
  if (session.canAny(['PRODUCTS_MANAGE', 'EXTENSIONS_MANAGE'])) {
    return '/catalogo';
  }
  if (session.can('INVENTORY_MANAGE')) {
    return '/magazzino';
  }
  return '/gestione';
}
