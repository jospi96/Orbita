import { InvoiceProposal } from '@core/api/generated/models';
import { invoiceTotals, suggestedKeys } from './invoice-totals';
import { monthToInvoice } from './invoicing-section';

describe('Proposte di fattura', () => {
  it('rounds only the totals, like the server', () => {
    expect(invoiceTotals([{ quantity: 7.5, rate: 33.33 }], 22)).toEqual({
      taxable: 249.98,
      vat: 55,
      total: 304.98,
    });
    const thirds = [
      { quantity: 0.5, rate: 0.01 },
      { quantity: 0.5, rate: 0.01 },
    ];
    expect(invoiceTotals(thirds, 0)).toEqual({ taxable: 0.01, vat: 0, total: 0.01 });
  });

  it('leaves out what waits for the client or needs a choice', () => {
    const lines = [
      { key: 'a', suggested: true, hold: null },
      { key: 'b', suggested: true, hold: 'CONFIRMATION_PENDING' },
      { key: 'c', suggested: false, hold: null },
    ];
    expect([...suggestedKeys({ lines } as InvoiceProposal)]).toEqual(['a']);
  });

  it('proposes the previous month in the first half of the month', () => {
    expect(monthToInvoice(new Date(2027, 0, 15))).toBe('2026-12');
    expect(monthToInvoice(new Date(2027, 0, 16))).toBe('2027-01');
  });
});
