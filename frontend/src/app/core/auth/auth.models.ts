import { CurrentUserResponse, TokenResponse } from '@core/api/generated/models';

export type { CurrentUserResponse as CurrentUser, TokenResponse };

export type Permission = CurrentUserResponse['permissions'][number];
export type SystemRole = CurrentUserResponse['roles'][number];

/** Quello che resta nel localStorage tra una visita e l'altra. */
export interface Session {
  accessToken: string;
  refreshToken: string;
  user: CurrentUserResponse;
}
