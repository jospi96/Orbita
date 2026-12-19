import { TokenResponse } from '@core/auth/auth.models';

/** Risposta di login di prova; i test sovrascrivono solo i campi che interessano. */
export function tokenResponse(overrides: Partial<TokenResponse['user']> = {}): TokenResponse {
  return {
    accessToken: 'access',
    refreshToken: 'refresh',
    tokenType: 'Bearer',
    expiresIn: 900,
    user: {
      id: 'u1',
      email: 'anna@salone.it',
      displayName: 'Anna',
      superAdmin: false,
      tenantId: 't1',
      roles: ['OPERATOR'],
      permissions: ['AGENDA_EDIT_OWN'],
      memberships: [{ tenantId: 't1', roles: ['OPERATOR'] }],
      ...overrides,
    },
  };
}
