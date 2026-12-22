import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MemberResponse, ProfileCatalogResponse } from '@core/api/generated/models';
import { AgendaUtentiInAgendaService, UtentiDelSaloneService } from '@core/api/generated/services';
import { SystemRole } from '@core/auth/auth.models';
import { problemMessage } from '@core/errors/problem-message';
import { PasswordInput } from '@shared/components/password-input/password-input';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { ROLE_LABELS } from '@shared/util/access-labels';
import { MIN_PASSWORD_LENGTH } from '@shared/util/password';
import { AgendaContext, StaffDraft, newStaffDraft, toStaffRequest } from './agenda-staff';
import { AgendaFields } from './agenda-fields';

interface Option {
  key: string;
  label: string;
  hint: string;
  /** Falso se il profilo ha permessi che chi modifica non può dare. */
  grantable: boolean;
}

/** Scheda di un utente nuovo o esistente: dati dell'account e profili. */
@Component({
  selector: 'app-member-editor',
  imports: [FormsModule, AgendaFields, Alert, Modal, PasswordInput],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal
      [label]="member() ? 'Modifica ' + member()!.displayName : 'Nuovo utente'"
      (closed)="closed.emit()"
    >
      <form class="stack" (ngSubmit)="save()" #f="ngForm">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (locked()) {
          <app-alert tone="info">
            Questo account lavora anche in altre aziende: qui puoi cambiare solo i suoi profili.
          </app-alert>
        }
        <div class="grid-2">
          <label class="field">
            Nome e cognome
            <input name="name" required maxlength="200" [disabled]="locked()" [(ngModel)]="name" />
          </label>
          <label class="field">
            Telefono (facoltativo)
            <input
              name="phone"
              type="tel"
              maxlength="30"
              [disabled]="locked()"
              [(ngModel)]="phone"
            />
          </label>
        </div>
        <label class="field">
          Email per l’accesso
          <input
            name="email"
            type="email"
            required
            email
            maxlength="254"
            autocomplete="off"
            [disabled]="locked()"
            [(ngModel)]="email"
          />
        </label>
        @if (!member()) {
          <app-password-input label="Password iniziale" [(value)]="password" />
          <p class="muted note">
            Se l’email ha già un account su Orbita, viene collegato quello e la password resta la
            sua.
          </p>
        }
        <fieldset>
          <legend>Profili</legend>
          <div class="options">
            @for (o of options(); track o.key) {
              <label class="option" [class.disabled]="!o.grantable">
                <input
                  type="checkbox"
                  [name]="'profile-' + o.key"
                  [checked]="chosen().has(o.key)"
                  [disabled]="!o.grantable"
                  (change)="toggle(o.key)"
                />
                <span>
                  {{ o.label }}
                  @if (o.hint) {
                    <small class="muted">{{ o.hint }}</small>
                  }
                </span>
              </label>
            }
          </div>
        </fieldset>
        @if (!member() && agenda(); as context) {
          <label class="option">
            <input
              type="checkbox"
              name="inAgenda"
              [checked]="staff() !== null"
              (change)="toggleAgenda(context)"
            />
            <span>
              Lavora in agenda
              <small class="muted">Riceve appuntamenti: scegli sedi e competenze.</small>
            </span>
          </label>
          @if (staff(); as draft) {
            <div class="card">
              <app-agenda-fields
                [agenda]="context"
                [draft]="draft"
                (draftChange)="staff.set($event)"
              />
            </div>
          }
        }
        <div class="row">
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="
              busy() ||
              f.invalid ||
              chosen().size === 0 ||
              (!member() && password().length < min) ||
              staff()?.locationIds?.length === 0
            "
          >
            {{ member() ? 'Salva' : 'Crea utente' }}
          </button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    .note {
      margin: 0;
    }
    .options {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(15rem, 1fr));
      gap: 0.6rem 1.25rem;
    }
    .option {
      display: flex;
      gap: 0.6rem;
      align-items: flex-start;
    }
    .option.disabled {
      opacity: 0.55;
    }
    .option input {
      margin-top: 0.2rem;
    }
    small {
      display: block;
    }
  `,
})
export class MemberEditor implements OnInit {
  private readonly api = inject(UtentiDelSaloneService);
  private readonly staffApi = inject(AgendaUtentiInAgendaService);

  readonly member = input.required<MemberResponse | null>();
  readonly catalog = input.required<ProfileCatalogResponse>();
  /** Dati dell'agenda, se l'azienda ce l'ha: un utente nuovo può nascere già operatore. */
  readonly agenda = input<AgendaContext | null>(null);
  readonly saved = output<MemberResponse>();
  readonly closed = output<void>();

  protected readonly min = MIN_PASSWORD_LENGTH;
  protected name = '';
  protected email = '';
  protected phone = '';
  protected readonly password = signal('');
  /** Profili scelti: il codice del ruolo o l'id del profilo personalizzato. */
  protected readonly chosen = signal<ReadonlySet<string>>(new Set());
  /** Dati da operatore dell'utente nuovo; nullo se non lavora in agenda. */
  protected readonly staff = signal<StaffDraft | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly locked = computed(() => this.member()?.accountEditable === false);
  protected readonly options = computed<Option[]>(() => [
    ...this.catalog().roles.map((r) => ({
      key: r.role,
      ...ROLE_LABELS[r.role],
      grantable: r.grantable,
    })),
    ...this.catalog().profiles.map((p) => ({
      key: p.id,
      label: p.name,
      hint: p.description ?? '',
      grantable: p.grantable,
    })),
  ]);

  ngOnInit(): void {
    const member = this.member();
    if (member) {
      this.name = member.displayName;
      this.email = member.email;
      this.phone = member.phone ?? '';
      this.chosen.set(new Set([...member.roles, ...member.profiles.map((p) => p.id)]));
    }
  }

  protected toggleAgenda(agenda: AgendaContext): void {
    this.staff.update((draft) => (draft ? null : newStaffDraft(agenda)));
  }

  protected toggle(key: string): void {
    const agenda = this.agenda();
    // Un operatore di solito lavora in agenda: si può sempre togliere la spunta.
    if (key === 'OPERATOR' && !this.chosen().has(key) && agenda && !this.member()) {
      this.staff.update((draft) => draft ?? newStaffDraft(agenda));
    }
    this.chosen.update((keys) => {
      const next = new Set(keys);
      if (!next.delete(key)) {
        next.add(key);
      }
      return next;
    });
  }

  protected save(): void {
    const member = this.member();
    const body = {
      displayName: this.name.trim(),
      email: this.email.trim(),
      phone: this.phone.trim() || undefined,
      roles: [...this.chosen()].filter((k): k is SystemRole => k in ROLE_LABELS),
      profileIds: [...this.chosen()].filter((k) => !(k in ROLE_LABELS)),
    };
    this.busy.set(true);
    this.error.set(null);
    const user = { ...body, password: this.password() };
    const staff = this.staff();
    let request = member
      ? this.api.userUpdate({ userId: member.userId, body })
      : this.api.userAdd({ body: user });
    if (!member && staff) {
      request = this.staffApi.staffMemberCreate({ body: { user, staff: toStaffRequest(staff) } });
    }
    request.subscribe({
      next: (saved) => this.saved.emit(saved),
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
