import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Alert } from '@shared/ui/alert/alert';
import { AgendaContext, StaffDraft, newStaffDraft, staffDraftOf } from './agenda-staff';

/** Campi da operatore di un utente: sedi, competenze, colore e prenotazione online. */
@Component({
  selector: 'app-agenda-fields',
  imports: [FormsModule, RouterLink, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (!agenda().locations.length) {
        <app-alert tone="info">
          Prima serve una sede:
          <a routerLink="/gestione" [queryParams]="{ scheda: 'sedi' }">aggiungila da Gestione</a>.
        </app-alert>
      }
      @if (linkable() && unlinked().length) {
        <label class="field">
          Operatore
          <select
            name="operatorId"
            [ngModel]="draft().operatorId"
            (ngModelChange)="link($event)"
            [ngModelOptions]="{ standalone: true }"
          >
            <option [ngValue]="null">Nuovo operatore</option>
            @for (o of unlinked(); track o.id) {
              <option [ngValue]="o.id">{{ o.displayName }} (già in agenda)</option>
            }
          </select>
          <small class="muted">
            Se la persona è già in agenda sceglila qui: tiene turni e appuntamenti.
          </small>
        </label>
      }
      <div class="grid-2">
        <label class="field">
          Nome in agenda
          <input
            name="staffName"
            maxlength="100"
            placeholder="Come il nome dell’utente"
            [ngModel]="draft().displayName"
            (ngModelChange)="patch({ displayName: $event })"
            [ngModelOptions]="{ standalone: true }"
          />
        </label>
        <label class="field">
          Colore in agenda
          <input
            name="staffColor"
            type="color"
            [ngModel]="draft().color"
            (ngModelChange)="patch({ color: $event })"
            [ngModelOptions]="{ standalone: true }"
          />
        </label>
      </div>
      <fieldset>
        <legend>Sedi in cui lavora</legend>
        <div class="options">
          @for (l of agenda().locations; track l.id) {
            <label class="option">
              <input
                type="checkbox"
                [name]="'location-' + l.id"
                [checked]="draft().locationIds.includes(l.id)"
                (change)="patch({ locationIds: toggled(draft().locationIds, l.id) })"
              />
              {{ l.name }}
            </label>
          }
        </div>
      </fieldset>
      @if (agenda().skills.length) {
        <fieldset>
          <legend>Competenze</legend>
          <div class="options">
            @for (s of agenda().skills; track s.id) {
              <label class="option">
                <input
                  type="checkbox"
                  [name]="'skill-' + s.id"
                  [checked]="draft().skillIds.includes(s.id)"
                  (change)="patch({ skillIds: toggled(draft().skillIds, s.id) })"
                />
                {{ s.name }}
              </label>
            }
          </div>
        </fieldset>
      }
      <label class="option">
        <input
          type="checkbox"
          name="bookableOnline"
          [checked]="draft().bookableOnline"
          (change)="patch({ bookableOnline: !draft().bookableOnline })"
        />
        I clienti possono prenotarlo online
      </label>
      @if (!draft().operatorId) {
        @if (draft().locationIds.length > 1) {
          <p class="muted note">
            Lavora in più sedi: dopo il salvataggio inserisci i turni di ogni sede da Gestione,
            scheda Staff. Senza turni non è prenotabile.
          </p>
        } @else {
          <label class="option">
            <input
              type="checkbox"
              name="shifts"
              [checked]="draft().shiftsFromOpeningHours"
              (change)="patch({ shiftsFromOpeningHours: !draft().shiftsFromOpeningHours })"
            />
            <span>
              Turni uguali agli orari della sede
              <small class="muted">
                Si cambiano da Gestione, scheda Staff. Senza turni non è prenotabile.
              </small>
            </span>
          </label>
        }
      }
    </div>
  `,
  styles: `
    .options {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(11rem, 1fr));
      gap: 0.5rem 1rem;
    }
    .option {
      display: flex;
      gap: 0.6rem;
      align-items: flex-start;
    }
    .option input {
      margin-top: 0.2rem;
    }
    .note {
      margin: 0;
    }
    small {
      display: block;
    }
    input[type='color'] {
      width: 4rem;
      height: 2.5rem;
      padding: 0.2rem;
    }
  `,
})
export class AgendaFields {
  readonly agenda = input.required<AgendaContext>();
  /** Vero se l'utente non ha ancora un operatore: se ne può scegliere uno senza account. */
  readonly linkable = input(true);
  readonly draft = model.required<StaffDraft>();

  protected readonly unlinked = computed(() =>
    this.agenda().operators.filter((o) => !o.userId && o.active),
  );

  protected patch(change: Partial<StaffDraft>): void {
    this.draft.update((draft) => ({ ...draft, ...change }));
  }

  protected link(operatorId: string | null): void {
    const operator = this.unlinked().find((o) => o.id === operatorId);
    this.draft.set(operator ? staffDraftOf(this.agenda(), operator) : newStaffDraft(this.agenda()));
  }

  protected toggled(ids: string[], id: string): string[] {
    return ids.includes(id) ? ids.filter((i) => i !== id) : [...ids, id];
  }
}
