/** Prefisso delle API REST versionate del backend. */
export const API_BASE = '/api/v1';

/** Chiamate della vetrina: le fa il cliente, anche se nello stesso browser c'e' un accesso dello staff. */
export function isShopRequest(url: string): boolean {
  return url.startsWith(`${API_BASE}/shop/`);
}

/** Chiamate dell'area cliente (account, appuntamenti, assistenza): l'azienda e' quella della pagina aperta. */
export function isCustomerAreaRequest(url: string): boolean {
  return url.startsWith(`${API_BASE}/customer-area/`);
}
