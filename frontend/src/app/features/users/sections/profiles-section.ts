import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { ProfileCatalogResponse, ProfileResponse } from '@core/api/generated/models';
import { ProfiliDiAccessoService } from '@core/api/generated/services';
import { Permission } from '@core/auth/auth.models';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { PERMISSION_LABELS, ROLE_LABELS } from '@shared/util/access-labels';
import { ProfileDraft, ProfileEditor } from './profile-editor';

interface Row {
  key: string;
  name: string;
  hint: string;
  permissions: Permission[];
  members: number;
  /** Presente solo per i profili personalizzati. */
  profile: ProfileResponse | null;
}

/** Profili predefiniti e personalizzati, con quello che permettono di fare. */
@Component({
  selector: 'app-profiles-section',
  imports: [Alert, ProfileEditor],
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
        <p class="muted">
          I profili predefiniti non si modificano: duplicane uno per adattarlo alla tua azienda.
        </p>
        <button class="btn btn--primary" type="button" (click)="create()">Nuovo profilo</button>
      </div>
      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Profilo</th>
              <th scope="col">Permessi</th>
              <th scope="col">Utenti</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (r of rows(); track r.key) {
              <tr>
                <td class="profile">
                  <span class="name">{{ r.name }}</span>
                  @if (!r.profile) {
                    <span class="badge">Predefinito</span>
                  }
                  @if (r.hint) {
                    <small class="muted">{{ r.hint }}</small>
                  }
                </td>
                <td class="permissions">{{ summary(r.permissions) }}</td>
                <td>{{ r.members }}</td>
                <td class="actions">
                  @if (r.profile?.grantable) {
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="edit(r.profile!)"
                    >
                      Modifica
                    </button>
                  }
                  <button class="btn btn--ghost btn--small" type="button" (click)="duplicate(r)">
                    Duplica
                  </button>
                  @if (r.profile?.grantable && r.members === 0) {
                    <button
                      class="btn btn--danger btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="remove(r)"
                    >
                      {{ removing() === r.key ? 'Conferma' : 'Elimina' }}
                    </button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (draft(); as d) {
      <app-profile-editor
        [draft]="d"
        [available]="catalog().permissions"
        (saved)="onSaved($event)"
        (closed)="draft.set(null)"
      />
    }
  `,
  styles: `
    .head {
      display: flex;
      flex-wrap: wrap;
      gap: 1rem;
      justify-content: space-between;
      align-items: center;
    }
    .head p {
      margin: 0;
    }
    .name {
      margin-right: 0.4rem;
      font-weight: 500;
    }
    .profile {
      min-width: 14rem;
    }
    .permissions {
      font-size: 0.875rem;
    }
    small {
      display: block;
    }
  `,
})
export class ProfilesSection {
  private readonly api = inject(ProfiliDiAccessoService);

  readonly catalog = input.required<ProfileCatalogResponse>();
  readonly changed = output<void>();

  protected readonly draft = signal<ProfileDraft | null>(null);
  protected readonly removing = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected readonly rows = computed<Row[]>(() => [
    ...this.catalog().roles.map((r) => ({
      key: r.role,
      name: ROLE_LABELS[r.role].label,
      hint: ROLE_LABELS[r.role].hint,
      permissions: r.permissions,
      members: r.members,
      profile: null,
    })),
    ...this.catalog().profiles.map((p) => ({
      key: p.id,
      name: p.name,
      hint: p.description ?? '',
      permissions: p.permissions,
      members: p.members,
      profile: p,
    })),
  ]);

  protected summary(permissions: Permission[]): string {
    const known = Object.keys(PERMISSION_LABELS) as Permission[];
    return known
      .filter((p) => permissions.includes(p))
      .map((p) => PERMISSION_LABELS[p].label)
      .join(', ');
  }

  protected create(): void {
    this.open({ id: null, name: '', description: '', permissions: [] });
  }

  protected edit(profile: ProfileResponse): void {
    this.open({
      id: profile.id,
      name: profile.name,
      description: profile.description ?? '',
      permissions: profile.permissions,
    });
  }

  protected duplicate(row: Row): void {
    const available = this.catalog().permissions;
    this.open({
      id: null,
      name: `${row.name} (copia)`,
      description: row.hint,
      permissions: row.permissions.filter((p) => available.includes(p)),
    });
  }

  protected onSaved(profile: ProfileResponse): void {
    this.draft.set(null);
    this.notice.set(`Profilo "${profile.name}" salvato.`);
    this.changed.emit();
  }

  /** Il primo clic chiede conferma, il secondo elimina. */
  protected remove(row: Row): void {
    if (this.removing() !== row.key) {
      this.removing.set(row.key);
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.api.profileDelete({ id: row.key }).subscribe({
      next: () => {
        this.busy.set(false);
        this.removing.set(null);
        this.notice.set(`Profilo "${row.name}" eliminato.`);
        this.changed.emit();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.removing.set(null);
        this.error.set(problemMessage(e));
      },
    });
  }

  private open(draft: ProfileDraft): void {
    this.error.set(null);
    this.notice.set(null);
    this.removing.set(null);
    this.draft.set(draft);
  }
}
