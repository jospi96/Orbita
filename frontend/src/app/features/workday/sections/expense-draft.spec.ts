import { ExpenseSettingsDto } from '@core/api/generated/models';
import { draftTotal, newItem, toDraft, toRequest, tripDays, withPeriod } from './expense-draft';

const RULES: ExpenseSettingsDto = {
  mileageRate: 0.45,
  allowanceItaly: 30,
  allowanceAbroad: 50,
  exemptItaly: 46.48,
  exemptAbroad: 77.47,
  receiptsRequired: true,
};

describe('expense draft', () => {
  const day = '2027-03-01';

  it('adds up items, kilometres and allowance', () => {
    const draft = {
      ...toDraft(null, day),
      area: 'ITALY' as const,
      allowanceDays: 2,
      items: [
        { ...newItem(day), amount: 12.3 },
        { ...newItem(day), kind: 'CAR' as const, km: 33.3, amount: 999 },
      ],
    };
    // 60 di indennità, 12,30 e 14,985 arrotondato a 14,99.
    expect(draftTotal(draft, RULES)).toBeCloseTo(87.29, 5);
  });

  it('counts both ends of the trip', () => {
    expect(tripDays({ startsOn: '2027-03-27', endsOn: '2027-03-29' })).toBe(3);
    expect(tripDays({ startsOn: '2027-03-29', endsOn: '2027-03-27' })).toBe(0);
  });

  it('keeps items and allowance inside the period', () => {
    const draft = { ...toDraft(null, '2027-03-20'), allowanceDays: 1 };
    const moved = withPeriod(withPeriod(draft, { startsOn: '2027-03-10' }), {
      endsOn: '2027-03-11',
    });
    expect(moved.items[0].day).toBe('2027-03-11');
    expect(moved.allowanceDays).toBe(1);
    expect(withPeriod(moved, { startsOn: '2027-03-15' }).endsOn).toBe('2027-03-15');
  });

  it('sends only what applies', () => {
    const request = toRequest({
      ...toDraft(null, day),
      title: ' Metro ',
      destination: 'Milano',
      allowanceDays: 3,
      items: [{ ...newItem(day), description: 'Biglietto', amount: 2.2, km: 5, rebillable: true }],
    });
    expect(request).toMatchObject({ title: 'Metro', allowanceDays: 0 });
    expect(request.destination).toBeUndefined();
    expect(request.targetId).toBeUndefined();
    expect(request.items[0]).toMatchObject({ amount: 2.2, rebillable: false });
    expect(request.items[0].km).toBeUndefined();
  });
});
