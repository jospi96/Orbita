import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { Observable } from 'rxjs';
import { MemberResponse, ProfileCatalogResponse } from '@core/api/generated/models';
import { UtentiDelSaloneService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { accessNames } from '@shared/util/access-labels';
import { AgendaContext, operatorOf } from './agenda-staff';
import { MemberAgenda } from './member-agenda';
import { MemberEditor } from './member-editor';
import { MemberPassword } from './member-password';

/** Utenti dell'azienda: elenco, aggiunta, modifica, sospensione e rimozione. */
@Component({
  selector: 'app-members-section',
  imports: [Alert, MemberAgenda, MemberEditor, MemberPassword],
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
          Chi lavora nell’azienda. I profili decidono quali sezioni vede e cosa può fare.
        </p>
        <button class="btn btn--primary" type="button" (click)="edit(null)">Nuovo utente</button>
      </div>
      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Utente</th>
              <th scope="col">Profili</th>
              @if (agenda()) {
                <th scope="col">Agenda</th>
              }
              <th scope="col">Stato</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (m of members(); track m.userId) {
              <tr>
                <td>
                  <span class="name">{{ m.displayName }}</span>
                  @if (isSelf(m)) {
                    <span class="muted"> (tu)</span>
                  }
                  <small class="muted">{{ m.email }}</small>
                </td>
                <td>
                  <div class="badges">
                    @for (name of names(m); track name) {
                      <span class="badge">{{ name }}</span>
                    }
                  </div>
                </td>
                @if (agenda()) {
                  <td>
                    @if (workplaces().get(m.userId); as places) {
                      {{ places }}
                    } @else {
                      <span class="muted">No</span>
                    }
                  </td>
                }
                <td>
                  @if (m.active) {
                    <span class="badge badge--success">Attivo</span>
                  } @else {
                    <span class="badge badge--danger">Sospeso</span>
                  }
                </td>
                <td class="actions">
                  @if (agenda()) {
                    <button class="btn btn--ghost btn--small" type="button" (click)="openAgenda(m)">
                      Agenda
                    </button>
                  }
                  @if (m.manageable) {
                    <button class="btn btn--ghost btn--small" type="button" (click)="edit(m)">
                      Modifica
                    </button>
                    @if (m.accountEditable) {
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        (click)="passwordOf.set(m)"
                      >
                        Password
                      </button>
                    }
                    @if (removing() === m.userId) {
                      <button
                        class="btn btn--danger btn--small"
                        type="button"
                        [disabled]="busy()"
                        (click)="remove(m)"
                      >
                        Conferma
                      </button>
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        (click)="removing.set(null)"
                      >
                        Annulla
                      </button>
                    } @else {
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        [disabled]="busy()"
                        (click)="toggle(m)"
                      >
                        {{ m.active ? 'Sospendi' : 'Riattiva' }}
                      </button>
                      <button
                        class="btn btn--danger btn--small"
                        type="button"
                        (click)="removing.set(m.userId)"
                      >
                        Rimuovi
                      </button>
                    }
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">Nessun utente.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      @if (withoutAccount(); as names) {
        <p class="muted note">
          In agenda senza un account: {{ names }}. Per dare loro un accesso crea l’utente, spunta
          «Lavora in agenda» e scegli l’operatore.
        </p>
      }
    </div>
    @if (editing(); as target) {
      <app-member-editor
        [member]="target.member"
        [catalog]="catalog()"
        [agenda]="agenda()"
        (saved)="onSaved($event)"
        (closed)="editing.set(null)"
      />
    }
    @if (agenda(); as context) {
      @if (agendaOf(); as member) {
        <app-member-agenda
          [member]="member"
          [agenda]="context"
          (saved)="onAgenda($event)"
          (closed)="agendaOf.set(null)"
        />
      }
    }
    @if (passwordOf(); as member) {
      <app-member-password
        [member]="member"
        (saved)="onPassword(member)"
        (closed)="passwordOf.set(null)"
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
    .note,
    .head p {
      margin: 0;
    }
    .name {
      font-weight: 500;
    }
    td small {
      display: block;
    }
    .badges {
      display: flex;
      flex-wrap: wrap;
      gap: 0.3rem;
    }
  `,
})
export class MembersSection {
  private readonly api = inject(UtentiDelSaloneService);
  private readonly session = inject(AuthSession);

  readonly members = input.required<MemberResponse[]>();
  readonly catalog = input.required<ProfileCatalogResponse>();
  readonly agenda = input<AgendaContext | null>(null);
  /** Utenti o profili cambiati: la pagina ricarica gli elenchi. */
  readonly changed = output<void>();

  /** Utente aperto nell'editor; `member` nullo per uno nuovo. */
  protected readonly editing = signal<{ member: MemberResponse | null } | null>(null);
  protected readonly passwordOf = signal<MemberResponse | null>(null);
  protected readonly agendaOf = signal<MemberResponse | null>(null);
  protected readonly removing = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  /** Le sedi di chi lavora in agenda, per utente. */
  protected readonly workplaces = computed(() => {
    const agenda = this.agenda();
    const places = new Map<string, string>();
    for (const member of agenda ? this.members() : []) {
      const operator = operatorOf(agenda!, member.userId);
      if (operator?.active) {
        const names = agenda!.locations
          .filter((l) => operator.locationIds.includes(l.id))
          .map((l) => l.name);
        places.set(member.userId, names.join(', ') || 'Nessuna sede aperta');
      }
    }
    return places;
  });
  /** Operatori attivi che non sono utenti, per esempio quelli inseriti prima. */
  protected readonly withoutAccount = computed(() =>
    (this.agenda()?.operators ?? [])
      .filter((o) => o.active && !o.userId)
      .map((o) => o.displayName)
      .join(', '),
  );

  protected isSelf(member: MemberResponse): boolean {
    return member.userId === this.session.user()?.id;
  }

  protected names(member: MemberResponse): string[] {
    return accessNames(
      member.roles,
      member.profiles.map((p) => p.name),
    );
  }

  protected edit(member: MemberResponse | null): void {
    this.clearMessages();
    this.editing.set({ member });
  }

  protected onSaved(member: MemberResponse): void {
    this.editing.set(null);
    this.notice.set(`${member.displayName} salvato.`);
    this.changed.emit();
  }

  protected openAgenda(member: MemberResponse): void {
    this.clearMessages();
    this.agendaOf.set(member);
  }

  protected onAgenda(message: string): void {
    this.agendaOf.set(null);
    this.notice.set(message);
    this.changed.emit();
  }

  protected onPassword(member: MemberResponse): void {
    this.passwordOf.set(null);
    this.error.set(null);
    this.notice.set(
      `Password di ${member.displayName} cambiata: ricorda di comunicare quella nuova.`,
    );
  }

  protected toggle(member: MemberResponse): void {
    const params = { userId: member.userId };
    this.run(
      member.active ? this.api.userSuspend(params) : this.api.userActivate(params),
      member.active
        ? `Accesso di ${member.displayName} sospeso.`
        : `Accesso di ${member.displayName} riattivato.`,
    );
  }

  protected remove(member: MemberResponse): void {
    this.run(
      this.api.userRemove({ userId: member.userId }),
      `${member.displayName} non fa più parte dell’azienda.` +
        (this.workplaces().has(member.userId)
          ? ' Se ha appuntamenti futuri resta in agenda finché non li sposti, ma i clienti non possono più prenotarlo.'
          : ''),
    );
  }

  private run(request: Observable<unknown>, message: string): void {
    this.clearMessages();
    this.busy.set(true);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.removing.set(null);
        this.notice.set(message);
        this.changed.emit();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.removing.set(null);
        this.error.set(problemMessage(e));
      },
    });
  }

  private clearMessages(): void {
    this.error.set(null);
    this.notice.set(null);
  }
}
