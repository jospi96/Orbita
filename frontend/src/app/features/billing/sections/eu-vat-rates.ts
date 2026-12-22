/**
 * Aliquote ordinarie dei paesi UE, Italia esclusa: punto di partenza per le regole OSS, da ricontrollare.
 * Fonte: https://europa.eu/youreurope/business/taxation/vat/vat-rules-rates (pagina del 13/07/2026).
 */
export const EU_STANDARD_RATES: Readonly<Record<string, number>> = {
  AT: 20,
  BE: 21,
  BG: 20,
  CY: 19,
  CZ: 21,
  DE: 19,
  DK: 25,
  EE: 24,
  ES: 21,
  FI: 25.5,
  FR: 20,
  GR: 24,
  HR: 25,
  HU: 27,
  IE: 23,
  LT: 21,
  LU: 17,
  LV: 21,
  MT: 18,
  NL: 21,
  PL: 23,
  PT: 23,
  RO: 21,
  SE: 25,
  SI: 22,
  SK: 23,
};
