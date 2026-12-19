import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { CategoryResponse, SkillResponse } from '@core/api/generated/models';
import { AgendaCatalogoService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Categorie di servizi e competenze degli operatori, raggruppate per categoria. */
@Component({
  selector: 'app-skills-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="grid-2">
        <div class="card stack">
          <h2>Categorie</h2>
          <ul class="plain-list">
            @for (c of categories(); track c.id) {
              <li>{{ c.name }}</li>
            } @empty {
              <li class="muted">Nessuna categoria.</li>
            }
          </ul>
          <form class="row" (ngSubmit)="createCategory()">
            <label class="field">
              Nuova categoria
              <input name="category" required maxlength="80" [(ngModel)]="categoryName" />
            </label>
            <button
              class="btn btn--primary"
              type="submit"
              [disabled]="busy() || !categoryName.trim()"
            >
              Aggiungi
            </button>
          </form>
        </div>

        <div class="card stack">
          <h2>Competenze</h2>
          @for (group of groups(); track group.name) {
            <div>
              <strong>{{ group.name }}</strong>
              <ul class="plain-list">
                @for (s of group.skills; track s.id) {
                  <li>{{ s.name }}</li>
                }
              </ul>
            </div>
          } @empty {
            <p class="muted">Nessuna competenza.</p>
          }
          <form class="row" (ngSubmit)="createSkill()">
            <label class="field">
              Nuova competenza
              <input name="skill" required maxlength="80" [(ngModel)]="skillName" />
            </label>
            <label class="field">
              Categoria
              <select name="skillCategory" [(ngModel)]="skillCategoryId">
                <option [ngValue]="null">Nessuna</option>
                @for (c of categories(); track c.id) {
                  <option [ngValue]="c.id">{{ c.name }}</option>
                }
              </select>
            </label>
            <button class="btn btn--primary" type="submit" [disabled]="busy() || !skillName.trim()">
              Aggiungi
            </button>
          </form>
        </div>
      </div>
    </div>
  `,
  styles: `
    .plain-list {
      margin: 0.25rem 0 0;
      padding-left: 1.1rem;
    }
  `,
})
export class SkillsSection {
  private readonly api = inject(AgendaCatalogoService);

  protected readonly categories = signal<CategoryResponse[]>([]);
  protected readonly skills = signal<SkillResponse[]>([]);
  protected readonly groups = computed(() => {
    const byCategory = new Map<string, SkillResponse[]>();
    const names = new Map(this.categories().map((c) => [c.id, c.name] as const));
    for (const skill of this.skills()) {
      const name = (skill.categoryId && names.get(skill.categoryId)) || 'Senza categoria';
      byCategory.set(name, [...(byCategory.get(name) ?? []), skill]);
    }
    return [...byCategory].map(([name, skills]) => ({ name, skills }));
  });
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected categoryName = '';
  protected skillName = '';
  protected skillCategoryId: string | null = null;

  constructor() {
    forkJoin([this.api.catalogCategories(), this.api.catalogSkills()]).subscribe({
      next: ([categories, skills]) => {
        this.categories.set(categories);
        this.skills.set(skills);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected createCategory(): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.catalogCreateCategory({ body: { name: this.categoryName.trim() } }).subscribe({
      next: (created) => {
        this.busy.set(false);
        this.categoryName = '';
        this.categories.update((list) => [...list, created]);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected createSkill(): void {
    this.busy.set(true);
    this.error.set(null);
    const body = { name: this.skillName.trim(), categoryId: this.skillCategoryId ?? undefined };
    this.api.catalogCreateSkill({ body }).subscribe({
      next: (created) => {
        this.busy.set(false);
        this.skillName = '';
        this.skills.update((list) => [...list, created]);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}
