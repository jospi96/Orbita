/** Colori proposti agli operatori senza un colore scelto, in ordine di priorita'. */
const PALETTE = [
  '#DB2777',
  '#2563EB',
  '#059669',
  '#D97706',
  '#7C3AED',
  '#0891B2',
  '#DC2626',
  '#4D7C0F',
];

/** Colore dell'operatore in agenda: quello salvato o uno della tavolozza in base alla posizione. */
export function operatorColor(color: string | null, index: number): string {
  return color ?? PALETTE[index % PALETTE.length];
}
