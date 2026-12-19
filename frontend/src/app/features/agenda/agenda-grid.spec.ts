import {
  addDays,
  atTime,
  hourMarks,
  isoDate,
  parseIsoDate,
  placeInColumn,
  startOfWeek,
  visibleRange,
} from './agenda-grid';

const day = new Date(2026, 11, 21);
const at = (h: number, m = 0) => new Date(2026, 11, 21, h, m).toISOString();

describe('agenda-grid', () => {
  it('handles local dates', () => {
    expect(isoDate(day)).toBe('2026-12-21');
    expect(parseIsoDate('2026-12-21').getTime()).toBe(day.getTime());
    expect(isoDate(startOfWeek(new Date(2026, 11, 24)))).toBe('2026-12-21');
    expect(isoDate(addDays(day, 11))).toBe('2027-01-01');
    expect(atTime('2026-12-21', '10:30').toISOString()).toBe(at(10, 30));
  });

  it('uses opening hours to pick the visible range', () => {
    const hours = [
      { dayOfWeek: 'MONDAY' as const, opensAt: '09:30:00', closesAt: '13:00:00' },
      { dayOfWeek: 'MONDAY' as const, opensAt: '14:00:00', closesAt: '18:30:00' },
      { dayOfWeek: 'SUNDAY' as const, opensAt: '06:00:00', closesAt: '07:00:00' },
    ];
    expect(visibleRange(hours, [day])).toEqual({ start: 540, end: 1140 });
    expect(visibleRange([], [day])).toEqual({ start: 480, end: 1200 });
    expect(hourMarks({ start: 540, end: 720 })).toEqual([540, 600, 660]);
  });

  it('places appointments and splits overlaps into lanes', () => {
    const range = { start: 540, end: 1140 };
    const placed = placeInColumn(
      [
        { id: 'a', startsAt: at(9), endsAt: at(10) },
        { id: 'b', startsAt: at(9, 30), endsAt: at(10, 30) },
        { id: 'c', startsAt: at(11), endsAt: at(11, 30) },
      ],
      day,
      range,
      1,
    );
    const byId = Object.fromEntries(placed.map((p) => [p.item.id, p]));
    expect(byId['a']).toMatchObject({ top: 0, height: 60, lane: 0, lanes: 2 });
    expect(byId['b']).toMatchObject({ top: 30, lane: 1, lanes: 2 });
    expect(byId['c']).toMatchObject({ top: 120, height: 30, lane: 0, lanes: 1 });
  });
});
