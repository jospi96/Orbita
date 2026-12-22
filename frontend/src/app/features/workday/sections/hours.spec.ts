import { TimesheetResponse, TimesheetWork, WorkDay } from '@core/api/generated/models';
import {
  Cells,
  cellKey,
  dayTotal,
  fillEmptyDays,
  hoursWarnings,
  incompleteDays,
  shownWorks,
  toCells,
  toEntries,
  writeCell,
} from './hours';

const day = (n: number, hours = 8, absenceHours = 0): WorkDay => ({
  day: `2027-03-0${n}`,
  hours,
  absenceHours,
  absence: null,
  holiday: null,
});
const work = (id: string, change: Partial<TimesheetWork> = {}): TimesheetWork => ({
  id,
  name: id,
  project: 'C-00001 Portale',
  clientName: 'Acme',
  startsOn: null,
  endsOn: null,
  open: true,
  ...change,
});
const sheet = (days: WorkDay[]) => ({ days }) as TimesheetResponse;

describe('hours', () => {
  it('fills only empty working days, without absences and within the assignment', () => {
    const days = [day(1), day(2), day(3, 8, 4), day(4, 8, 8), day(5), day(6, 0)];
    const before: Cells = { [cellKey('2027-03-01', 'altro')]: 2 };
    const cells = fillEmptyDays(sheet(days), before, work('w', { endsOn: '2027-03-04' }));
    expect(cells).toEqual({
      [cellKey('2027-03-01', 'altro')]: 2,
      [cellKey('2027-03-02', 'w')]: 8,
      [cellKey('2027-03-03', 'w')]: 4,
    });
    expect(incompleteDays(sheet(days), cells)).toBe(2);
  });

  it('rounds a day of 7 hours and 36 minutes to the half hour and calls it complete', () => {
    const cells = fillEmptyDays(sheet([day(1, 7.6)]), {}, work('w'));
    expect(dayTotal(cells, '2027-03-01')).toBe(7.5);
    expect(incompleteDays(sheet([day(1, 7.6)]), cells)).toBe(0);
  });

  it('warns about hours written on a day of approved leave', () => {
    const cells = { [cellKey('2027-03-01', 'w')]: 8, [cellKey('2027-03-02', 'w')]: 8 };
    expect(hoursWarnings(sheet([day(1), day(2)]), cells)).toEqual([]);
    expect(hoursWarnings(sheet([day(1), day(2, 8, 8)]), cells)).toEqual([
      'Un giorno ha ore di lavoro anche se c’è un’assenza approvata.',
    ]);
  });

  it('drops emptied cells and survives the round trip', () => {
    const cells = writeCell({}, cellKey('2027-03-01', 'w'), 3.5);
    expect(toCells(toEntries(cells))).toEqual(cells);
    expect(writeCell(cells, cellKey('2027-03-01', 'w'), null)).toEqual({});
  });

  it('shows internal activities only when used or added', () => {
    const works = [
      work('w'),
      work('corso', { project: null }),
      work('riunioni', { project: null }),
    ];
    const cells = { [cellKey('2027-03-01', 'corso')]: 1 };
    expect(shownWorks(works, cells, []).map((w) => w.id)).toEqual(['w', 'corso']);
    expect(shownWorks(works, {}, ['riunioni']).map((w) => w.id)).toEqual(['w', 'riunioni']);
  });
});
