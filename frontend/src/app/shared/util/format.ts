/** Importi e date come li scrive il back office, in italiano. */
export function formatMoney(amount: number, currency: string): string {
  return new Intl.NumberFormat('it', { style: 'currency', currency }).format(amount);
}

export function formatDateTime(iso: string): string {
  return new Intl.DateTimeFormat('it', { dateStyle: 'short', timeStyle: 'short' }).format(
    new Date(iso),
  );
}
