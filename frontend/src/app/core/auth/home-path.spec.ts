import { AuthSession } from './auth-session';
import { Permission } from './auth.models';
import { homePath } from './home-path';

function session(superAdmin: boolean, permissions: Permission[] = []): AuthSession {
  return {
    loggedIn: () => true,
    superAdmin: () => superAdmin,
    can: (p: Permission) => permissions.includes(p),
    canAny: (ps: readonly Permission[]) => ps.some((p) => permissions.includes(p)),
  } as unknown as AuthSession;
}

describe('homePath', () => {
  it('sends the super admin without a chosen tenant to the platform settings', () => {
    expect(homePath(session(true), false)).toBe('/impostazioni');
  });

  it('sends the super admin with a chosen tenant to the agenda', () => {
    expect(homePath(session(true), true)).toBe('/agenda');
  });

  it('ignores the tenant choice for staff', () => {
    expect(homePath(session(false, ['AGENDA_VIEW_ALL']), false)).toBe('/agenda');
  });
});
