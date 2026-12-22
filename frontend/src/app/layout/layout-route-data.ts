/** Proprieta' delle rotte che i layout sanno leggere. */
export interface LayoutRouteData {
  /** Mostra l'immagine di copertina del salone sopra la pagina (pagine pubbliche). */
  cover?: boolean;
  /** Funziona anche se il super admin non ha scelto un'azienda (impostazioni, account, accesso). */
  platform?: boolean;
}
