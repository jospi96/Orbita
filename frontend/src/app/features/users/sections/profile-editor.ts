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
import { ProfileResponse } from '@core/api/generated/models';
import { ProfiliDiAccessoService } from '@core/api/generated/services';
import { Permission } from '@core/auth/auth.models';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { PERMISSION_AREAS, PERMISSION_LABELS } from '@shared/util/access-labels';

/** Profilo da scrivere nell'editor; `id` nullo per uno nuovo. */
export interface ProfileDraft {
  id: string | null;
  name: string;
  description: string;
  permissions: Permission[];
}

/** Nome e permessi di un profilo personalizzato, divisi per area. */
@Component({
  selector: 'app-profile-editor',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [label]="draft().id ? 'Modifica profilo' : 'Nuovo profilo'" (closed)="closed.emit()">
      <form class="stack" (ngSubmit)="save()" #f="ngForm">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        <label class="field">
          Nome
          <input name="name" required maxlength="80" [(ngModel)]="name" />
        </label>
        <label class="field">
          Descrizione (facoltativa)
          <input name="description" maxlength="300" [(ngModel)]="description" />
        </label>
        @for (area of areas(); track area.name) {
          <fieldset>
            <legend>{{ area.name }}</legend>
            <div class="options">
              @for (p of area.permissions; track p) {
                <label class="option">
                  <input
                    type="checkbox"
                    [name]="p"
                    [checked]="chosen().has(p)"
                    (change)="toggle(p)"
                  />
                  <span>
                    {{ labels[p].label }}
                    <small class="muted">{{ labels[p].hint }}</small>
                  </span>
                </label>
              }
            </div>
          </fieldset>
        }
        <div class="row">
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="busy() || f.invalid || chosen().size === 0"
          >
            Salva profilo
          </button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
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
    .option input {
      margin-top: 0.2rem;
    }
    small {
      display: block;
    }
  `,
})
export class ProfileEditor implements OnInit {
  private readonly api = inject(ProfiliDiAccessoService);

  readonly draft = input.required<ProfileDraft>();
  /** Permessi che chi modifica può dare in questa azienda. */
  readonly available = input.required<Permission[]>();
  readonly saved = output<ProfileResponse>();
  readonly closed = output<void>();

  protected readonly labels = PERMISSION_LABELS;
  protected name = '';
  protected description = '';
  protected readonly chosen = signal<ReadonlySet<Permission>>(new Set());
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly areas = computed(() => {
    const known = Object.keys(PERMISSION_LABELS) as Permission[];
    return PERMISSION_AREAS.map((name) => ({
      name,
      permissions: known.filter(
        (p) => PERMISSION_LABELS[p].area === name && this.available().includes(p),
      ),
    })).filter((area) => area.permissions.length > 0);
  });

  ngOnInit(): void {
    const draft = this.draft();
    this.name = draft.name;
    this.description = draft.description;
    this.chosen.set(new Set(draft.permissions));
  }

  protected toggle(permission: Permission): void {
    this.chosen.update((current) => {
      const next = new Set(current);
      if (!next.delete(permission)) {
        next.add(permission);
      }
      return next;
    });
  }

  protected save(): void {
    const id = this.draft().id;
    const body = {
      name: this.name.trim(),
      description: this.description.trim() || undefined,
      permissions: [...this.chosen()],
    };
    this.busy.set(true);
    this.error.set(null);
    const request = id ? this.api.profileUpdate({ id, body }) : this.api.profileCreate({ body });
    request.subscribe({
      next: (profile) => this.saved.emit(profile),
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
