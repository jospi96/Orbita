import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AgreementRequest, AgreementResponse } from '@core/api/generated/models';
import { PersonaleContrattiNazionaliService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';

interface MinimumDraft {
  level: string;
  validFrom: string;
  amount: number | null;
}

/** Regole e minimi di un contratto nazionale. */
@Component({
  selector: 'app-agreement-editor',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal
      [label]="agreementId() ? 'Modifica contratto nazionale' : 'Nuovo contratto nazionale'"
      (closed)="closed.emit()"
    >
      <form class="stack" (ngSubmit)="save()" #f="ngForm">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (draft.notes) {
          <app-alert tone="info">{{ draft.notes }}</app-alert>
        }
        <label class="field">
          Nome
          <input name="name" required maxlength="150" [(ngModel)]="draft.name" />
        </label>
        <div class="grid-2">
          <label class="field">
            Mensilità
            <input
              name="monthsPerYear"
              type="number"
              min="12"
              max="16"
              required
              [(ngModel)]="draft.monthsPerYear"
            />
          </label>
          <label class="field">
            Divisore orario
            <input
              name="hourlyDivisor"
              type="number"
              min="1"
              step="0.01"
              required
              [(ngModel)]="draft.hourlyDivisor"
            />
          </label>
          <label class="field">
            Ore a settimana
            <input
              name="weeklyHours"
              type="number"
              min="1"
              max="48"
              step="0.01"
              required
              [(ngModel)]="draft.weeklyHours"
            />
          </label>
          <label class="field">
            Ferie (ore l’anno)
            <input
              name="leaveHours"
              type="number"
              min="0"
              max="600"
              step="0.01"
              required
              [(ngModel)]="draft.leaveHours"
            />
          </label>
          <label class="field">
            Permessi (ore l’anno)
            <input
              name="permitHours"
              type="number"
              min="0"
              max="400"
              step="0.01"
              required
              [(ngModel)]="draft.permitHours"
            />
          </label>
          <label class="field">
            Scadenza del contratto
            <input name="expiresOn" type="date" [(ngModel)]="draft.expiresOn" />
          </label>
        </div>
        <fieldset>
          <legend>Minimi mensili lordi a tempo pieno</legend>
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Livello</th>
                <th scope="col">Valido dal</th>
                <th scope="col">Importo (€)</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (m of minimums(); track m; let i = $index) {
                <tr>
                  <td>
                    <input
                      aria-label="Livello"
                      [name]="'level-' + i"
                      required
                      maxlength="20"
                      [(ngModel)]="m.level"
                    />
                  </td>
                  <td>
                    <input
                      aria-label="Valido dal"
                      type="date"
                      [name]="'from-' + i"
                      required
                      [(ngModel)]="m.validFrom"
                    />
                  </td>
                  <td>
                    <input
                      aria-label="Importo"
                      type="number"
                      min="0.01"
                      step="0.01"
                      [name]="'amount-' + i"
                      required
                      [(ngModel)]="m.amount"
                    />
                  </td>
                  <td>
                    <button class="btn btn--danger btn--small" type="button" (click)="remove(m)">
                      Togli
                    </button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
          <button class="btn btn--ghost btn--small" type="button" (click)="add()">
            Aggiungi un minimo
          </button>
        </fieldset>
        <label class="field">
          Note
          <textarea name="notes" rows="3" maxlength="1000" [(ngModel)]="draft.notes"></textarea>
        </label>
        <div class="row">
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="busy() || f.invalid || minimums().length === 0"
          >
            Salva
          </button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    td input {
      width: 100%;
      min-width: 5rem;
    }
    fieldset .btn--ghost {
      margin-top: 0.75rem;
    }
  `,
})
export class AgreementEditor implements OnInit {
  private readonly api = inject(PersonaleContrattiNazionaliService);

  /** Nullo per un contratto nuovo, anche se parte da un modello. */
  readonly agreementId = input.required<string | null>();
  readonly agreement = input.required<AgreementRequest>();
  readonly saved = output<AgreementResponse>();
  readonly closed = output<void>();

  protected draft!: Omit<AgreementRequest, 'minimums'>;
  protected readonly minimums = signal<MinimumDraft[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const { minimums, ...rest } = this.agreement();
    this.draft = { ...rest };
    this.minimums.set(minimums.map((m) => ({ ...m })));
  }

  protected add(): void {
    this.minimums.update((list) => [...list, { level: '', validFrom: '', amount: null }]);
  }

  protected remove(minimum: MinimumDraft): void {
    this.minimums.update((list) => list.filter((m) => m !== minimum));
  }

  protected save(): void {
    const id = this.agreementId();
    const body: AgreementRequest = {
      ...this.draft,
      name: this.draft.name.trim(),
      expiresOn: this.draft.expiresOn || undefined,
      notes: this.draft.notes?.trim() || undefined,
      minimums: this.minimums().map((m) => ({
        level: m.level.trim(),
        validFrom: m.validFrom,
        amount: m.amount ?? 0,
      })),
    };
    this.busy.set(true);
    this.error.set(null);
    const request = id
      ? this.api.agreementUpdate({ id, body })
      : this.api.agreementCreate({ body });
    request.subscribe({
      next: (saved) => this.saved.emit(saved),
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
