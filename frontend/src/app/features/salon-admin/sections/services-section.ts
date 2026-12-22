import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { catchError, forkJoin, of } from 'rxjs';
import {
  CategoryResponse,
  ServicePhaseDto,
  ServiceResponse,
  SkillResponse,
} from '@core/api/generated/models';
import { AgendaCatalogoService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

interface ServiceDraft {
  name: string;
  categoryId: string | null;
  price: number;
  phases: ServicePhaseDto[];
  requiredSkillIds: string[];
}

function emptyDraft(): ServiceDraft {
  return {
    name: '',
    categoryId: null,
    price: 0,
    phases: [{ name: 'Servizio', durationMinutes: 30, occupiesOperator: true }],
    requiredSkillIds: [],
  };
}

/** Catalogo dei servizi, con le fasi (per esempio la posa del colore che libera l'operatore). */
@Component({
  selector: 'app-services-section',
  imports: [FormsModule, Alert, CurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Servizio</th>
              <th scope="col">Categoria</th>
              <th scope="col">Durata</th>
              <th scope="col">Prezzo</th>
              <th scope="col">Competenze richieste</th>
            </tr>
          </thead>
          <tbody>
            @for (s of services(); track s.id) {
              <tr>
                <td>
                  {{ s.name }}
                  @if (s.phases.length > 1) {
                    <small class="muted">({{ s.phases.length }} fasi)</small>
                  }
                </td>
                <td>{{ s.categoryId ? categoryNames().get(s.categoryId) : '-' }}</td>
                <td>{{ s.durationMinutes }} min</td>
                <td>{{ s.price | currency: 'EUR' }}</td>
                <td>{{ skillList(s) }}</td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">Nessun servizio.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>

      <form class="card stack" (ngSubmit)="create()">
        <h2>Nuovo servizio</h2>
        <div class="grid-2">
          <label class="field">
            Nome
            <input name="name" required maxlength="120" [(ngModel)]="draft.name" />
          </label>
          <label class="field">
            Categoria
            <select name="category" [(ngModel)]="draft.categoryId">
              <option [ngValue]="null">Nessuna</option>
              @for (c of categories(); track c.id) {
                <option [ngValue]="c.id">{{ c.name }}</option>
              }
            </select>
          </label>
          <label class="field">
            Prezzo (€)
            <input
              name="price"
              type="number"
              min="0"
              step="0.5"
              required
              [(ngModel)]="draft.price"
            />
          </label>
        </div>
        <fieldset class="stack">
          <legend>Fasi</legend>
          @for (p of draft.phases; track $index; let i = $index) {
            <div class="row">
              <label class="field">
                Fase
                <input [name]="'phase-name-' + i" required maxlength="80" [(ngModel)]="p.name" />
              </label>
              <label class="field">
                Minuti
                <input
                  [name]="'phase-min-' + i"
                  type="number"
                  min="5"
                  max="720"
                  step="5"
                  required
                  [(ngModel)]="p.durationMinutes"
                />
              </label>
              <label class="check">
                <input
                  [name]="'phase-busy-' + i"
                  type="checkbox"
                  [(ngModel)]="p.occupiesOperator"
                />
                Impegna l'operatore
              </label>
              @if (draft.phases.length > 1) {
                <button class="btn btn--ghost btn--small" type="button" (click)="removePhase(i)">
                  Rimuovi
                </button>
              }
            </div>
          }
          <div>
            <button class="btn btn--ghost btn--small" type="button" (click)="addPhase()">
              Aggiungi fase
            </button>
          </div>
        </fieldset>
        @if (skills().length) {
          <fieldset class="stack">
            <legend>Competenze richieste</legend>
            <div class="row">
              @for (k of skills(); track k.id) {
                <label class="check">
                  <input
                    type="checkbox"
                    [checked]="draft.requiredSkillIds.includes(k.id)"
                    (change)="toggleSkill(k.id)"
                  />
                  {{ k.name }}
                </label>
              }
            </div>
          </fieldset>
        }
        <div class="row">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">
            Aggiungi servizio
          </button>
        </div>
      </form>
    </div>
  `,
})
export class ServicesSection {
  private readonly api = inject(AgendaCatalogoService);

  protected readonly services = signal<ServiceResponse[]>([]);
  protected readonly categories = signal<CategoryResponse[]>([]);
  protected readonly skills = signal<SkillResponse[]>([]);
  protected readonly categoryNames = computed(
    () => new Map(this.categories().map((c) => [c.id, c.name] as const)),
  );
  private readonly skillNames = computed(
    () => new Map(this.skills().map((s) => [s.id, s.name] as const)),
  );
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected draft = emptyDraft();

  constructor() {
    // Categorie e competenze servono solo a etichette e scelte: senza, i servizi si vedono lo stesso.
    forkJoin([
      this.api.catalogServices(),
      this.api.catalogCategories().pipe(catchError(() => of([]))),
      this.api.catalogSkills().pipe(catchError(() => of([]))),
    ]).subscribe({
      next: ([services, categories, skills]) => {
        this.services.set(services);
        this.categories.set(categories);
        this.skills.set(skills);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected skillList(service: ServiceResponse): string {
    const names = service.requiredSkillIds.map((id) => this.skillNames().get(id) ?? '?');
    return names.length ? names.join(', ') : '-';
  }

  protected addPhase(): void {
    this.draft.phases = [
      ...this.draft.phases,
      { name: 'Posa', durationMinutes: 20, occupiesOperator: false },
    ];
  }

  protected removePhase(index: number): void {
    this.draft.phases = this.draft.phases.filter((_, i) => i !== index);
  }

  protected toggleSkill(id: string): void {
    const ids = this.draft.requiredSkillIds;
    this.draft.requiredSkillIds = ids.includes(id) ? ids.filter((s) => s !== id) : [...ids, id];
  }

  protected create(): void {
    if (this.busy()) {
      return;
    }
    const { categoryId, ...rest } = this.draft;
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    this.api
      .catalogCreateService({ body: { ...rest, categoryId: categoryId ?? undefined } })
      .subscribe({
        next: (created) => {
          this.busy.set(false);
          this.services.update((list) => [...list, created]);
          this.notice.set(`Servizio "${created.name}" aggiunto.`);
          this.draft = emptyDraft();
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }
}
