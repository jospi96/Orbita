export type SystemRole = 'ADMIN' | 'MANAGER' | 'OPERATOR';

export interface TenantMembership {
  tenantId: string;
  roles: SystemRole[];
}

export interface CurrentUser {
  id: string;
  email: string;
  displayName: string;
  superAdmin: boolean;
  /** Salone corrente; null per il super admin che lavora sulla piattaforma. */
  tenantId: string | null;
  roles: SystemRole[];
  permissions: string[];
  memberships: TenantMembership[];
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: CurrentUser;
}

export interface Session {
  accessToken: string;
  refreshToken: string;
  user: CurrentUser;
}
