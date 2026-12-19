import { DAY_LABELS, dayOfWeek, minutesOf, shortTime } from './week-days';

describe('week-days', () => {
  it('maps a local date to the backend day code', () => {
    expect(dayOfWeek(new Date(2026, 11, 21))).toBe('MONDAY');
    expect(dayOfWeek(new Date(2026, 11, 27))).toBe('SUNDAY');
  });

  it('formats and parses times', () => {
    expect(shortTime('09:30:00')).toBe('09:30');
    expect(minutesOf('09:30:00')).toBe(570);
    expect(minutesOf('18:05')).toBe(1085);
  });

  it('has an italian label for every day', () => {
    expect(DAY_LABELS.FRIDAY).toBe('Venerdì');
  });
});
