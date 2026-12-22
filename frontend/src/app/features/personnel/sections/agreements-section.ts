import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { forkJoin } from 'rxjs';
import { AgreementRequest, AgreementResponse, AgreementTemplate } from '@core/api/generated/models';
import { PersonaleContrattiNazionaliService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate } from '@shared/util/format';
import { AgreementEditor } from './agreement-editor';
import { levelsOf } from './minimums';

const EMPTY: AgreementRequest = {
  name: '',
  monthsPerYear: 13,
  hourlyDivisor: 173,
  weeklyHours: 40,
  leaveHours: 160,
  permitHours: 0,
  minimums: [],
};

/** Contratti nazionali dell'azienda: si parte da un modello o da zero e si correggono qui. */
@Component({
  selector: 'app-agreements-section',
  imports: [Alert, AgreementEditor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="head">
        <p class="muted">
          Mensilità, orario, ferie, permessi e minimi per livello. Un aumento è una riga in più con
          la sua data: quelli vecchi restano.
        </p>
        <div class="row">
          @for (t of available(); track t.code) {
            <button
              class="btn btn--ghost"
              type="button"
              (click)="editing.set({ id: null, agreement: t.agreement })"
            >
              Aggiungi {{ t.agreement.name }}
            </button>
          }
          <button
            class="btn btn--primary"
            type="button"
            (click)="editing.set({ id: null, agreement: empty })"
          >
            Nuovo contratto
          </button>
        </div>
      </div>
      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Contratto</th>
              <th scope="col" class="num">Mensilità</th>
              <th scope="col" class="num">Divisore</th>
              <th scope="col" class="num">Ferie</th>
              <th scope="col" class="num">Permessi</th>
              <th scope="col">Livelli</th>
              <th scope="col">Scadenza</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (a of agreements(); track a.id) {
              <tr>
                <td>{{ a.name }}</td>
                <td class="num">{{ a.monthsPerYear }}</td>
                <td class="num">{{ a.hourlyDivisor }}</td>
                <td class="num">{{ a.leaveHours }}&nbsp;ore</td>
                <td class="num">{{ a.permitHours }}&nbsp;ore</td>
                <td>{{ levels(a).join(', ') }}</td>
                <td>{{ a.expiresOn ? date(a.expiresOn) : '' }}</td>
                <td class="actions">
                  @if (deleting() === a.id) {
                    <button class="btn btn--danger btn--small" type="button" (click)="remove(a)">
                      Conferma
                    </button>
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="deleting.set(null)"
                    >
                      Annulla
                    </button>
                  } @else {
                    <button class="btn btn--ghost btn--small" type="button" (click)="edit(a)">
                      Modifica
                    </button>
                    <button
                      class="btn btn--danger btn--small"
                      type="button"
                      (click)="deleting.set(a.id)"
                    >
                      Elimina
                    </button>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="8" class="muted">
                  Nessun contratto nazionale. Aggiungine uno già compilato con i pulsanti qui sopra.
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (editing(); as target) {
      <app-agreement-editor
        [agreementId]="target.id"
        [agreement]="target.agreement"
        (saved)="onSaved($event)"
        (closed)="editing.set(null)"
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
      flex: 1 1 20rem;
      margin: 0;
    }
    .num {
      text-align: right;
    }
    .actions {
      text-align: right;
      white-space: nowrap;
    }
  `,
})
export class AgreementsSection {
  private readonly api = inject(PersonaleContrattiNazionaliService);

  protected readonly empty = EMPTY;
  protected readonly date = formatDate;
  protected readonly levels = levelsOf;
  protected readonly agreements = signal<AgreementResponse[]>([]);
  private readonly templates = signal<AgreementTemplate[]>([]);
  protected readonly editing = signal<{ id: string | null; agreement: AgreementRequest } | null>(
    null,
  );
  protected readonly deleting = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  /** Modelli non ancora aggiunti. */
  protected readonly available = computed(() => {
    const names = new Set(this.agreements().map((a) => a.name));
    return this.templates().filter((t) => !names.has(t.agreement.name));
  });

  constructor() {
    forkJoin([this.api.agreementList(), this.api.agreementTemplates()]).subscribe({
      next: ([agreements, templates]) => {
        this.agreements.set(agreements);
        this.templates.set(templates);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected edit(a: AgreementResponse): void {
    const { id, expiresOn, notes, ...rest } = a;
    this.editing.set({
      id,
      agreement: { ...rest, expiresOn: expiresOn ?? undefined, notes: notes ?? undefined },
    });
  }

  protected onSaved(saved: AgreementResponse): void {
    this.editing.set(null);
    this.agreements.update((list) =>
      [...list.filter((a) => a.id !== saved.id), saved].sort((a, b) =>
        a.name.localeCompare(b.name),
      ),
    );
  }

  protected remove(agreement: AgreementResponse): void {
    this.deleting.set(null);
    this.error.set(null);
    this.api.agreementDelete({ id: agreement.id }).subscribe({
      next: () => this.agreements.update((list) => list.filter((a) => a.id !== agreement.id)),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
