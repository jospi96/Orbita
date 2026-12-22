import { AgendaContext, newStaffDraft, operatorOf, toStaffRequest } from './agenda-staff';

const location = (id: string) => ({
  id,
  name: id,
  address: null,
  timeZone: 'Europe/Rome',
  active: true,
  openingHours: [],
});
const operator = (id: string, active: boolean) => ({
  id,
  active,
  displayName: id,
  priority: 1,
  bookableOnline: true,
  locationIds: [],
  categoryIds: [],
  skillIds: [],
  color: null,
  userId: 'u1',
});
const agenda: AgendaContext = {
  operators: [operator('old', false), operator('current', true)],
  locations: [location('a')],
  skills: [],
};

describe('agenda staff', () => {
  it('chooses the only location for a new operator, none when there are more', () => {
    expect(newStaffDraft(agenda).locationIds).toEqual(['a']);
    const two = { ...agenda, locations: [location('a'), location('b')] };
    expect(newStaffDraft(two).locationIds).toEqual([]);
  });

  it('prefers the active operator of a user', () => {
    expect(operatorOf(agenda, 'u1')?.id).toBe('current');
    expect(operatorOf(agenda, 'u2')).toBeNull();
  });

  it('copies the opening hours as shifts only with one location', () => {
    const draft = newStaffDraft(agenda);
    expect(toStaffRequest(draft).shiftsFromOpeningHours).toBe(true);
    expect(toStaffRequest({ ...draft, locationIds: ['a', 'b'] }).shiftsFromOpeningHours).toBe(
      false,
    );
  });
});
