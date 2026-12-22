import { InvoiceProposal, InvoiceProposalLine } from '@core/api/generated/models';

export interface InvoiceTotals {
  taxable: number;
  vat: number;
  total: number;
}

/** Totali come li calcola il server: si sommano gli importi esatti e si arrotonda solo alla fine. */
export function invoiceTotals(
  lines: readonly Pick<InvoiceProposalLine, 'quantity' | 'rate'>[],
  vatRate: number,
): InvoiceTotals {
  // Quantità e tariffe hanno due decimali: in centesimi il prodotto è un numero intero.
  const exact = lines.reduce(
    (sum, l) => sum + Math.round(l.quantity * 100) * Math.round(l.rate * 100),
    0,
  );
  const taxable = Math.round(exact / 100);
  const vat = Math.round((taxable * Math.round(vatRate * 100)) / 10_000);
  return { taxable: taxable / 100, vat: vat / 100, total: (taxable + vat) / 100 };
}

/** Righe già scelte: quelle da fatturare adesso e senza niente da aspettare. */
export function suggestedKeys(proposal: InvoiceProposal): Set<string> {
  return new Set(proposal.lines.filter((l) => l.suggested && !l.hold).map((l) => l.key));
}
