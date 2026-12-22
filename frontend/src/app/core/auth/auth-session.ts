import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, finalize, map, shareReplay, tap, throwError } from 'rxjs';
import { AccessoService } from '@core/api/generated/services';
import { TenantStore } from '@core/tenant/tenant.store';
import { Permission, Session, TokenResponse } from './auth.models';

const STORAGE_KEY = 'orbita.session';

/** Chiamate di accesso: non portano il token, altrimenti un token scaduto bloccherebbe il rinnovo. */
export const PUBLIC_AUTH_PATHS: readonly string[] = [
  AccessoService.AuthLoginPath,
  AccessoService.AuthRefreshPath,
  AccessoService.AuthLogoutPath,
  AccessoService.AuthSwitchTenantPath,
];

/**
 * Sessione dello staff: token, utente e permessi. Il refresh token resta nel localStorage per
 * sopravvivere alla chiusura della scheda; il backend lo ruota a ogni rinnovo.
 */
@Injectable({ providedIn: 'root' })
export class AuthSession {
  private readonly api = inject(AccessoService);
  private readonly tenants = inject(TenantStore);
  private readonly session = signal<Session | null>(readStored());
  private refreshing: Observable<string> | null = null;

  readonly user = computed(() => this.session()?.user ?? null);
  readonly loggedIn = computed(() => this.session() !== null);
  readonly superAdmin = computed(() => this.user()?.superAdmin ?? false);

  accessToken(): string | null {
    return this.session()?.accessToken ?? null;
  }

  can(permission: Permission): boolean {
    return this.user()?.permissions.includes(permission) ?? false;
  }

  canAny(permissions: readonly Permission[]): boolean {
    return permissions.some((p) => this.can(p));
  }

  login(email: string, password: string): Observable<void> {
    return this.api
      .authLogin({ body: { email, password } })
      .pipe(map((tokens) => this.store(tokens)));
  }

  /** Rinnova i token una sola volta anche se piu' richieste ricevono 401 insieme. */
  refresh(): Observable<string> {
    const refreshToken = this.session()?.refreshToken;
    if (!refreshToken) {
      return throwError(() => new Error('Nessuna sessione da rinnovare'));
    }
    this.refreshing ??= this.api.authRefresh({ body: { refreshToken } }).pipe(
      // Se nel frattempo l'utente e' uscito, i token nuovi non vanno salvati.
      tap((tokens) => {
        if (this.session()?.refreshToken === refreshToken) {
          this.store(tokens);
        }
      }),
      map((tokens) => tokens.accessToken),
      finalize(() => (this.refreshing = null)),
      shareReplay(1),
    );
    return this.refreshing;
  }

  switchTenant(tenantId: string): Observable<void> {
    const refreshToken = this.session()?.refreshToken ?? '';
    return this.api
      .authSwitchTenant({ body: { refreshToken, tenantId } })
      .pipe(map((tokens) => this.store(tokens)));
  }

  /** Cambia la propria password: il backend chiude le altre sessioni e manda token nuovi per questa. */
  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.api
      .authChangePassword({ body: { currentPassword, newPassword } })
      .pipe(map((tokens) => this.store(tokens)));
  }

  logout(): void {
    const refreshToken = this.session()?.refreshToken;
    if (refreshToken) {
      this.api.authLogout({ body: { refreshToken } }).subscribe({ error: () => undefined });
    }
    this.clear();
  }

  /** Chiude la sessione senza chiamare il backend, per esempio quando il rinnovo fallisce. */
  clear(): void {
    localStorage.removeItem(STORAGE_KEY);
    this.session.set(null);
  }

  private store(tokens: TokenResponse): void {
    const session: Session = {
      accessToken: tokens.accessToken,
      refreshToken: tokens.refreshToken,
      user: tokens.user,
    };
    localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
    this.session.set(session);
    if (tokens.user.tenantId) {
      this.tenants.set(tokens.user.tenantId);
    }
  }
}

function readStored(): Session | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as Session) : null;
  } catch {
    return null;
  }
}
