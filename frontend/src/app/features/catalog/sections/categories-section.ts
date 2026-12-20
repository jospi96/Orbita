import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ProductCategoryResponse } from '@core/api/generated/models';
import {
  CatalogoCategorieService,
  CatalogoLingueService,
  CatalogoVetrinaService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Categorie e sottocategorie del catalogo, mostrate con il percorso completo. */
@Component({
  selector: 'app-categories-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Categorie</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <table class="table">
        <tbody>
          @for (c of categories(); track c.id) {
            <tr>
              <td>{{ c.path }}</td>
              <td class="actions">
                <button class="btn btn--small btn--ghost" type="button" (click)="toggleNames(c)">
                  Nomi per lingua
                </button>
                <button class="btn btn--small btn--danger" type="button" (click)="remove(c)">
                  Elimina
                </button>
              </td>
            </tr>
            @if (namesOf() === c.id) {
              <tr>
                <td colspan="2">
                  <form class="row" (ngSubmit)="saveNames(c)">
                    @for (l of languages(); track l) {
                      <label class="field">
                        Nome {{ l.toUpperCase() }}
                        <input
                          [name]="'name-' + l"
                          maxlength="100"
                          [placeholder]="c.name"
                          [(ngModel)]="names[l]"
                        />
                      </label>
                    }
                    <button class="btn btn--primary" type="submit" [disabled]="busy()">
                      Salva
                    </button>
                  </form>
                </td>
              </tr>
            }
          } @empty {
            <tr>
              <td class="muted">Nessuna categoria.</td>
            </tr>
          }
        </tbody>
      </table>
      <form class="row" (ngSubmit)="create()">
        <label class="field">
          Nuova categoria
          <input name="category" required maxlength="100" [(ngModel)]="name" />
        </label>
        <label class="field">
          Dentro
          <select name="parent" [(ngModel)]="parentId">
            <option [ngValue]="null">Primo livello</option>
            @for (c of categories(); track c.id) {
              <option [ngValue]="c.id">{{ c.path }}</option>
            }
          </select>
        </label>
        <button class="btn btn--primary" type="submit" [disabled]="busy() || !name.trim()">
          Aggiungi
        </button>
      </form>
    </div>
  `,
  styles: `
    .actions {
      text-align: right;
    }
  `,
})
export class CategoriesSection {
  private readonly api = inject(CatalogoCategorieService);
  private readonly shopApi = inject(CatalogoVetrinaService);
  private readonly settings = inject(CatalogoLingueService);

  protected readonly categories = signal<ProductCategoryResponse[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly languages = signal<string[]>([]);
  protected readonly namesOf = signal<string | null>(null);
  protected names: Record<string, string> = {};
  protected name = '';
  protected parentId: string | null = null;

  constructor() {
    this.reload();
    this.settings.catalogSettingsGet().subscribe({
      next: (s) => this.languages.set(s.languages),
      error: (e: unknown) => this.fail(e),
    });
  }

  /** Il nome della categoria nelle altre lingue serve a menu e filtri del negozio online. */
  protected toggleNames(category: ProductCategoryResponse): void {
    if (this.namesOf() === category.id) {
      this.namesOf.set(null);
      return;
    }
    this.shopApi.productShopCategoryNames({ categoryId: category.id }).subscribe({
      next: (names) => {
        this.names = { ...names };
        this.namesOf.set(category.id);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected saveNames(category: ProductCategoryResponse): void {
    this.start();
    const body = Object.fromEntries(
      Object.entries(this.names).filter(([, value]) => value?.trim()),
    );
    this.shopApi.productShopReplaceCategoryNames({ categoryId: category.id, body }).subscribe({
      next: () => {
        this.busy.set(false);
        this.namesOf.set(null);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected create(): void {
    this.start();
    const body = { name: this.name.trim(), parentId: this.parentId ?? undefined, sortOrder: 0 };
    this.api.productCategoryCreate({ body }).subscribe({
      next: () => {
        this.name = '';
        this.reload();
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected remove(category: ProductCategoryResponse): void {
    this.start();
    this.api.productCategoryDelete({ id: category.id }).subscribe({
      next: () => this.reload(),
      error: (e: unknown) => this.fail(e),
    });
  }

  private reload(): void {
    this.api.productCategoryList().subscribe({
      next: (list) => {
        this.busy.set(false);
        this.categories.set(list);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private start(): void {
    this.busy.set(true);
    this.error.set(null);
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}
