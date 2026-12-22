import { quantityLabel } from './labels';
import { emptyLine, linesTotal } from './work-line';

describe('work lines', () => {
  it('sums rate by quantity and ignores what is still empty', () => {
    const lines = [
      { ...emptyLine(), rate: 400, quantity: 20 },
      { ...emptyLine(), rate: 33.33, quantity: 7.5 },
      emptyLine(),
    ];
    expect(linesTotal(lines)).toBeCloseTo(8249.98, 2);
  });

  it('writes a lump sum without a quantity', () => {
    expect(quantityLabel({ unit: 'FIXED', quantity: 1 })).toBe('a corpo');
    expect(quantityLabel({ unit: 'HOUR', quantity: 7.5 })).toBe('7,5 ore');
  });
});
