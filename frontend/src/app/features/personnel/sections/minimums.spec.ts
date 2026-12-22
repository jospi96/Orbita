import { AgreementResponse } from '@core/api/generated/models';
import { levelsOf, minimumOn } from './minimums';

const AGREEMENT: AgreementResponse = {
  id: 'a1',
  name: 'Commercio',
  monthsPerYear: 14,
  hourlyDivisor: 168,
  weeklyHours: 40,
  leaveHours: 173,
  permitHours: 104,
  expiresOn: null,
  notes: null,
  minimums: [
    { level: 'III', validFrom: '2027-02-01', amount: 2070.63 },
    { level: 'III', validFrom: '2026-11-01', amount: 2024.38 },
    { level: 'IV', validFrom: '2026-11-01', amount: 1818.75 },
  ],
};

describe('minimi dei contratti nazionali', () => {
  it('uses the latest minimum already in force on that day', () => {
    expect(minimumOn(AGREEMENT, 'III', '2027-01-31')?.amount).toBe(2024.38);
    expect(minimumOn(AGREEMENT, 'III', '2027-02-01')?.amount).toBe(2070.63);
    expect(minimumOn(AGREEMENT, 'III', '2026-10-31')).toBeNull();
  });

  it('lists each level once', () => {
    expect(levelsOf(AGREEMENT)).toEqual(['III', 'IV']);
  });
});
