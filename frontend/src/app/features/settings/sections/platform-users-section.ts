import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';
import {
  PlatformUserAccess,
  PlatformUserPageResponse,
  PlatformUserResponse,
  TenantResponse,
} from '@core/api/generated/models';
import { PiattaformaTenantService, PiattaformaUtentiService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { PasswordInput } from '@shared/components/password-input/password-input';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { accessNames } from '@shared/util/access-labels';
import { MIN_PASSWORD_LENGTH } from '@shared/util/password';

const PAGE_SIZE = 50;
/** Valore della scelta "Accesso" per creare un super admin invece che un amministratore d'azienda. */
const PLATFORM = 'platform';

interface AccountDraft {
  user: PlatformUserResponse | null;
  name: string;
  email: string;
  phone: string;
  access: string;
}

/** Tutti gli account della piattaforma, con le aziende in cui lavorano (super admin). */
@Component({
  selector: 'app-platform-users-section',
  imports: [FormsModule, Alert, Modal, PasswordInput],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="head">
        <form class="row" role="search" (ngSubmit)="load(0)">
          <label class="field">
            Cerca per nome o email
            <input name="q" type="search" [(ngModel)]="query" />
          </label>
          <button class="btn btn--ghost" type="submit">Cerca</button>
        </form>
        <button class="btn btn--primary" type="button" (click)="open(null)">Nuovo utente</button>
      </div>
      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Utente</th>
              <th scope="col">Aziende e profili</th>
              <th scope="col">Stato</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (u of page()?.items; track u.id) {
              <tr>
                <td>
                  <span class="name">{{ u.displayName }}</span>
                  <small class="muted">{{ u.email }}</small>
                </td>
                <td>
                  @if (u.superAdmin) {
                    <span class="badge badge--warning">Super admin</span>
                  }
                  @for (a of u.access; track a.tenantId) {
                    <div>
                      <button class="link" type="button" (click)="manage(a)">
                        {{ a.tenantName }}
                      </button>
                      <span class="muted"> {{ names(a) }}{{ a.active ? '' : ' (sospeso)' }} </span>
                    </div>
                  }
                </td>
                <td>
                  @if (u.active) {
                    <span class="badge badge--success">Attivo</span>
                  } @else {
                    <span class="badge badge--danger">Disattivato</span>
                  }
                </td>
                <td class="actions">
                  <button class="btn btn--ghost btn--small" type="button" (click)="open(u)">
                    Modifica
                  </button>
                  @if (u.id !== ownId()) {
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="openPassword(u)"
                    >
                      Password
                    </button>
                    <button
                      class="btn btn--small"
                      type="button"
                      [class.btn--danger]="u.active"
                      [disabled]="busy()"
                      (click)="toggle(u)"
                    >
                      {{ u.active ? 'Disattiva' : 'Riattiva' }}
                    </button>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="4" class="muted">Nessun utente trovato.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      @if (page(); as p) {
        @if (p.total > p.size) {
          <div class="row">
            <button
              class="btn btn--ghost btn--small"
              type="button"
              [disabled]="p.page === 0"
              (click)="load(p.page - 1)"
            >
              Precedenti
            </button>
            <span class="muted">{{ p.total }} utenti</span>
            <button
              class="btn btn--ghost btn--small"
              type="button"
              [disabled]="(p.page + 1) * p.size >= p.total"
              (click)="load(p.page + 1)"
            >
              Successivi
            </button>
          </div>
        }
      }
    </div>
    @if (draft(); as d) {
      <app-modal
        [label]="d.user ? 'Modifica ' + d.user.displayName : 'Nuovo utente'"
        (closed)="draft.set(null)"
      >
        <form class="stack" (ngSubmit)="save(d)" #f="ngForm">
          @if (formError(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          @if (!d.user) {
            <label class="field">
              Accesso
              <select name="access" required [(ngModel)]="d.access">
                <option value="" disabled>Scegli</option>
                @for (t of tenants(); track t.id) {
                  <option [value]="t.id">Amministratore di {{ t.name }}</option>
                }
                <option [value]="platform">Super admin della piattaforma</option>
              </select>
              <small class="muted">
                Per dare altri profili apri l’azienda e vai in Utenti e profili.
              </small>
            </label>
          }
          <label class="field">
            Nome e cognome
            <input name="name" required maxlength="200" [(ngModel)]="d.name" />
          </label>
          <label class="field">
            Email per l’accesso
            <input
              name="email"
              type="email"
              required
              email
              maxlength="254"
              autocomplete="off"
              [(ngModel)]="d.email"
            />
          </label>
          @if (d.user) {
            <label class="field">
              Telefono (facoltativo)
              <input name="phone" type="tel" maxlength="30" [(ngModel)]="d.phone" />
            </label>
          } @else {
            <app-password-input label="Password iniziale" [(value)]="password" />
          }
          <div class="row">
            <button
              class="btn btn--primary"
              type="submit"
              [disabled]="busy() || f.invalid || (!d.user && password().length < min)"
            >
              {{ d.user ? 'Salva' : 'Crea utente' }}
            </button>
          </div>
        </form>
      </app-modal>
    }
    @if (passwordOf(); as u) {
      <app-modal [label]="'Password di ' + u.displayName" (closed)="passwordOf.set(null)">
        <form class="stack" (ngSubmit)="savePassword(u)">
          @if (formError(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          <app-password-input label="Password nuova" [(value)]="password" />
          <div class="row">
            <button
              class="btn btn--primary"
              type="submit"
              [disabled]="busy() || password().length < min"
            >
              Cambia password
            </button>
          </div>
        </form>
      </app-modal>
    }
  `,
  styles: `
    .head {
      display: flex;
      flex-wrap: wrap;
      gap: 1rem;
      justify-content: space-between;
      align-items: flex-end;
    }
    .name {
      font-weight: 500;
    }
    td small {
      display: block;
    }
    .link {
      padding: 0;
      border: 0;
      background: none;
      color: var(--color-primary);
      font: inherit;
      cursor: pointer;
    }
    .link:hover {
      text-decoration: underline;
    }
  `,
})
export class PlatformUsersSection {
  private readonly api = inject(PiattaformaUtentiService);
  private readonly tenantsApi = inject(PiattaformaTenantService);
  private readonly tenant = inject(TenantStore);
  private readonly session = inject(AuthSession);
  private readonly router = inject(Router);

  protected readonly platform = PLATFORM;
  protected readonly min = MIN_PASSWORD_LENGTH;
  protected query = '';
  protected readonly page = signal<PlatformUserPageResponse | null>(null);
  protected readonly tenants = signal<TenantResponse[]>([]);
  protected readonly draft = signal<AccountDraft | null>(null);
  protected readonly passwordOf = signal<PlatformUserResponse | null>(null);
  protected readonly password = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.load(0);
    this.tenantsApi.platformTenantList().subscribe({
      next: (list) => this.tenants.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected ownId(): string | undefined {
    return this.session.user()?.id;
  }

  protected names(access: PlatformUserAccess): string {
    return accessNames(access.roles, access.profiles).join(', ');
  }

  protected load(page: number): void {
    this.api.platformUserSearch({ q: this.query.trim(), page, size: PAGE_SIZE }).subscribe({
      next: (result) => this.page.set(result),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  /** Apre gli utenti dell'azienda, dove si cambiano i profili. */
  protected manage(access: PlatformUserAccess): void {
    this.tenant.set(access.tenantId);
    void this.router.navigate(['/utenti']);
  }

  protected open(user: PlatformUserResponse | null): void {
    this.reset();
    this.draft.set({
      user,
      name: user?.displayName ?? '',
      email: user?.email ?? '',
      phone: user?.phone ?? '',
      access: '',
    });
  }

  protected openPassword(user: PlatformUserResponse): void {
    this.reset();
    this.passwordOf.set(user);
  }

  protected save(draft: AccountDraft): void {
    const displayName = draft.name.trim();
    const email = draft.email.trim();
    const password = this.password();
    let request: Observable<unknown>;
    if (draft.user) {
      const body = { displayName, email, phone: draft.phone.trim() || undefined };
      request = this.api.platformUserUpdate({ id: draft.user.id, body });
    } else if (draft.access === PLATFORM) {
      request = this.api.platformUserCreateSuperAdmin({ body: { displayName, email, password } });
    } else {
      request = this.tenantsApi.platformMemberAdd({
        tenantId: draft.access,
        body: { displayName, email, password, roles: ['ADMIN'], profileIds: [] },
      });
    }
    this.run(request, `${displayName} salvato.`);
  }

  protected savePassword(user: PlatformUserResponse): void {
    this.run(
      this.api.platformUserSetPassword({ id: user.id, body: { password: this.password() } }),
      `Password di ${user.displayName} cambiata.`,
    );
  }

  protected toggle(user: PlatformUserResponse): void {
    this.reset();
    this.run(
      user.active
        ? this.api.platformUserSuspend({ id: user.id })
        : this.api.platformUserActivate({ id: user.id }),
      user.active ? `${user.displayName} disattivato.` : `${user.displayName} riattivato.`,
    );
  }

  private run(request: Observable<unknown>, message: string): void {
    const inForm = this.draft() !== null || this.passwordOf() !== null;
    this.busy.set(true);
    this.formError.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.draft.set(null);
        this.passwordOf.set(null);
        this.notice.set(message);
        this.load(this.page()?.page ?? 0);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        (inForm ? this.formError : this.error).set(problemMessage(e));
      },
    });
  }

  private reset(): void {
    this.error.set(null);
    this.formError.set(null);
    this.notice.set(null);
    this.password.set('');
  }
}
