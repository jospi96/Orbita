import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import { MemberResponse, ProfileCatalogResponse } from '@core/api/generated/models';
import {
  AgendaCatalogoService,
  AgendaStaffService,
  ProfiliDiAccessoService,
  SediService,
  UtentiDelSaloneService,
} from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { Alert } from '@shared/ui/alert/alert';
import { AgendaContext } from './sections/agenda-staff';
import { MembersSection } from './sections/members-section';
import { ProfilesSection } from './sections/profiles-section';

type Tab = 'utenti' | 'profili';

/** Utenti dell'azienda e profili con i permessi (chi ha USERS_MANAGE). */
@Component({
  selector: 'app-users-page',
  imports: [Alert, MembersSection, ProfilesSection],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <div class="page-header">
        <h1>Utenti e profili</h1>
      </div>
      @if (needsTenant()) {
        <app-alert tone="info">
          Scegli un’azienda dal menu per gestirne utenti e profili. Tutti gli account della
          piattaforma sono in Impostazioni, scheda Utenti.
        </app-alert>
      } @else {
        <div class="tabs" role="tablist">
          @for (t of tabs; track t.id) {
            <button
              type="button"
              role="tab"
              [attr.aria-selected]="tab() === t.id"
              (click)="tab.set(t.id)"
            >
              {{ t.label }}
            </button>
          }
        </div>
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (catalog(); as c) {
          @if (tab() === 'utenti') {
            <app-members-section
              [members]="members()"
              [catalog]="c"
              [agenda]="agenda()"
              (changed)="load()"
            />
          } @else {
            <app-profiles-section [catalog]="c" (changed)="load()" />
          }
        }
      }
    </section>
  `,
})
export class UsersPage {
  private readonly usersApi = inject(UtentiDelSaloneService);
  private readonly profilesApi = inject(ProfiliDiAccessoService);
  private readonly staffApi = inject(AgendaStaffService);
  private readonly locationsApi = inject(SediService);
  private readonly servicesApi = inject(AgendaCatalogoService);
  private readonly session = inject(AuthSession);
  private readonly tenant = inject(TenantStore);

  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'utenti', label: 'Utenti' },
    { id: 'profili', label: 'Profili e permessi' },
  ];
  protected readonly tab = signal<Tab>('utenti');
  protected readonly members = signal<MemberResponse[]>([]);
  protected readonly catalog = signal<ProfileCatalogResponse | null>(null);
  /** Nullo se l'azienda non ha l'agenda o chi legge non gestisce lo staff. */
  protected readonly agenda = signal<AgendaContext | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly needsTenant = computed(
    () => this.session.superAdmin() && !this.tenant.tenantId(),
  );

  constructor() {
    // Il super admin può cambiare azienda restando su questa pagina.
    effect((onCleanup) => {
      this.tenant.tenantId();
      if (this.needsTenant()) {
        return;
      }
      this.catalog.set(null);
      const request = this.load();
      onCleanup(() => request.unsubscribe());
    });
  }

  protected load() {
    const lists = forkJoin([this.usersApi.userList(), this.profilesApi.profileCatalog()]).pipe(
      switchMap(([members, catalog]) =>
        this.loadAgenda(catalog).pipe(map((agenda) => ({ members, catalog, agenda }))),
      ),
    );
    return lists.subscribe({
      next: ({ members, catalog, agenda }) => {
        this.error.set(null);
        this.agenda.set(agenda);
        this.members.set(members);
        this.catalog.set(catalog);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private loadAgenda(catalog: ProfileCatalogResponse): Observable<AgendaContext | null> {
    // Il catalogo elenca solo i permessi dei moduli attivi: in un negozio questo non c'è.
    if (!catalog.permissions.includes('STAFF_MANAGE')) {
      return of(null);
    }
    return forkJoin({
      operators: this.staffApi.staffList({ includeInactive: true }),
      locations: this.locationsApi.locationList(),
      skills: this.servicesApi.catalogSkills(),
    });
  }
}
