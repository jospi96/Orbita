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
import { forkJoin } from 'rxjs';
import {
  BrandResponse,
  ProductAttributeResponse,
  ProductCategoryResponse,
  ProductRequest,
  ProductResponse,
  VariantResponse,
} from '@core/api/generated/models';
import {
  CatalogoAttributiService,
  CatalogoCategorieService,
  CatalogoLingueService,
  CatalogoMarchiService,
  CatalogoProdottiService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ProductExtras } from './product-extras';
import { PRODUCT_STATUS_LABELS } from './labels';

interface TranslationDraft {
  title: string;
  description: string;
}

interface ProductDraft {
  code: string;
  type: ProductRequest['type'];
  brandId: string | null;
  vatRate: number;
  categoryIds: string[];
  translations: Record<string, TranslationDraft>;
  price: number | null;
  barcode: string;
}

interface VariantDraft {
  code: string;
  barcode: string;
  price: number;
  active: boolean;
  weightGrams: number | null;
}

function emptyDraft(languages: string[]): ProductDraft {
  return {
    code: '',
    type: 'PHYSICAL',
    brandId: null,
    vatRate: 22,
    categoryIds: [],
    translations: Object.fromEntries(languages.map((l) => [l, { title: '', description: '' }])),
    price: null,
    barcode: '',
  };
}

/**
 * Scheda prodotto: dati, traduzioni per lingua, categorie, stato e varianti. Le varianti si generano
 * dalle combinazioni dei valori degli attributi scelti; un prodotto semplice ha una variante sola.
 */
@Component({
  selector: 'app-product-editor',
  imports: [FormsModule, Alert, ProductExtras],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <div class="row between">
        <button class="btn btn--ghost" type="button" (click)="closed.emit()">
          ← Torna all'elenco
        </button>
        @if (product(); as p) {
          <div class="row">
            <span class="badge" [class.badge--success]="p.status === 'PUBLISHED'">
              {{ statusLabels[p.status] }}
            </span>
            <select
              aria-label="Stato del prodotto"
              [ngModel]="p.status"
              [ngModelOptions]="{ standalone: true }"
              [disabled]="busy()"
              (ngModelChange)="changeStatus(p, $event)"
            >
              <option value="DRAFT">Bozza</option>
              <option value="LOCAL">In vendita localmente</option>
              <option value="PUBLISHED">Pubblicato online</option>
            </select>
          </div>
        }
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }

      <form class="card stack" (ngSubmit)="save()">
        <h2>{{ product() ? 'Prodotto ' + product()!.code : 'Nuovo prodotto' }}</h2>
        <div class="row">
          <label class="field">
            Codice prodotto
            <input name="code" required maxlength="64" [(ngModel)]="draft.code" />
          </label>
          <label class="field">
            Tipo
            <select name="type" [(ngModel)]="draft.type">
              <option value="PHYSICAL">Fisico</option>
              <option value="VIRTUAL">Virtuale</option>
            </select>
          </label>
          <label class="field">
            Marchio
            <select name="brand" [(ngModel)]="draft.brandId">
              <option [ngValue]="null">Nessuno</option>
              @for (b of brands(); track b.id) {
                <option [ngValue]="b.id">{{ b.name }}</option>
              }
            </select>
          </label>
          <label class="field">
            Aliquota IVA (%)
            <input
              name="vat"
              type="number"
              min="0"
              max="100"
              step="0.01"
              [(ngModel)]="draft.vatRate"
            />
          </label>
        </div>

        @for (lang of languages(); track lang) {
          <fieldset class="stack">
            <legend>
              {{ lang.toUpperCase() }}{{ lang === defaultLanguage() ? ' (predefinita)' : '' }}
            </legend>
            <label class="field">
              Titolo
              <input
                [name]="'title-' + lang"
                maxlength="200"
                [required]="lang === defaultLanguage()"
                [(ngModel)]="draft.translations[lang].title"
              />
            </label>
            <label class="field">
              Descrizione
              <textarea
                [name]="'description-' + lang"
                rows="3"
                maxlength="10000"
                [(ngModel)]="draft.translations[lang].description"
              ></textarea>
            </label>
          </fieldset>
        }

        @if (categories().length) {
          <fieldset>
            <legend>Categorie</legend>
            <div class="row">
              @for (c of categories(); track c.id) {
                <label class="check">
                  <input
                    type="checkbox"
                    [checked]="draft.categoryIds.includes(c.id)"
                    (change)="toggleCategory(c.id)"
                  />
                  {{ c.path }}
                </label>
              }
            </div>
          </fieldset>
        }

        @if (!product()) {
          <div class="row">
            <label class="field">
              Prezzo IVA inclusa (prodotto senza varianti)
              <input name="price" type="number" min="0" step="0.01" [(ngModel)]="draft.price" />
            </label>
            <label class="field">
              Codice a barre
              <input name="barcode" maxlength="64" [(ngModel)]="draft.barcode" />
            </label>
          </div>
          <p class="muted">
            Lascia vuoto il prezzo se il prodotto ha varianti: le generi dopo il salvataggio.
          </p>
        }
        <div>
          <button class="btn btn--primary" type="submit" [disabled]="busy() || !canSave()">
            Salva prodotto
          </button>
        </div>
      </form>

      @if (product(); as p) {
        <div class="card stack">
          <h2>Varianti</h2>
          <table class="table">
            <thead>
              <tr>
                <th>Valori</th>
                <th>Codice</th>
                <th>Codice a barre</th>
                <th>Prezzo</th>
                <th>Peso (g)</th>
                <th>Attiva</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              @for (v of p.variants; track v.id) {
                <tr>
                  <td>{{ valuesOf(v) }}</td>
                  <td>
                    <input
                      [attr.aria-label]="'Codice ' + v.code"
                      [(ngModel)]="variantDrafts[v.id].code"
                    />
                  </td>
                  <td>
                    <input
                      [attr.aria-label]="'Barcode ' + v.code"
                      [(ngModel)]="variantDrafts[v.id].barcode"
                    />
                  </td>
                  <td>
                    <input
                      type="number"
                      min="0"
                      step="0.01"
                      [attr.aria-label]="'Prezzo ' + v.code"
                      [(ngModel)]="variantDrafts[v.id].price"
                    />
                  </td>
                  <td>
                    <input
                      type="number"
                      min="0"
                      step="1"
                      [attr.aria-label]="'Peso ' + v.code"
                      [(ngModel)]="variantDrafts[v.id].weightGrams"
                    />
                  </td>
                  <td>
                    <input
                      type="checkbox"
                      [attr.aria-label]="'Attiva ' + v.code"
                      [(ngModel)]="variantDrafts[v.id].active"
                    />
                  </td>
                  <td>
                    <button
                      class="btn btn--small btn--ghost"
                      type="button"
                      [disabled]="busy()"
                      (click)="saveVariant(v)"
                    >
                      Salva
                    </button>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="6" class="muted">
                    Nessuna variante: generale dagli attributi qui sotto.
                  </td>
                </tr>
              }
            </tbody>
          </table>

          <app-product-extras [product]="p" />

          @if (attributes().length) {
            <h3>Genera varianti</h3>
            <p class="muted">
              Scegli i valori: si crea una variante per ogni combinazione mancante, con il prezzo
              indicato e un codice composto dal codice prodotto e dai valori.
            </p>
            @for (a of attributes(); track a.id) {
              <fieldset>
                <legend>{{ a.name }}</legend>
                <div class="row">
                  @for (val of a.values; track val.id) {
                    <label class="check">
                      <input
                        type="checkbox"
                        [checked]="chosen().has(val.id)"
                        (change)="toggleValue(val.id)"
                      />
                      {{ val.value }}
                    </label>
                  }
                </div>
              </fieldset>
            }
            <form class="row" (ngSubmit)="generate(p)">
              <label class="field">
                Prezzo delle nuove varianti
                <input
                  name="generatePrice"
                  type="number"
                  min="0"
                  step="0.01"
                  [(ngModel)]="generatePrice"
                />
              </label>
              <button
                class="btn btn--primary"
                type="submit"
                [disabled]="busy() || !chosen().size || generatePrice === null"
              >
                Genera varianti
              </button>
            </form>
          } @else {
            <p class="muted">Per avere varianti crea prima gli attributi nella scheda Attributi.</p>
          }
        </div>
      }
    </div>
  `,
  styles: `
    .between {
      justify-content: space-between;
    }
    fieldset {
      border: 1px solid var(--color-border, #e5e7eb);
      border-radius: var(--radius, 8px);
      padding: 0.75rem;
    }
    td input:not([type='checkbox']) {
      width: 100%;
      min-width: 6rem;
    }
  `,
})
export class ProductEditor implements OnInit {
  private readonly products = inject(CatalogoProdottiService);
  private readonly brandsApi = inject(CatalogoMarchiService);
  private readonly categoriesApi = inject(CatalogoCategorieService);
  private readonly attributesApi = inject(CatalogoAttributiService);
  private readonly settingsApi = inject(CatalogoLingueService);

  readonly productId = input<string | null>(null);
  readonly closed = output<void>();
  readonly saved = output<ProductResponse>();

  protected readonly statusLabels = PRODUCT_STATUS_LABELS;
  protected readonly product = signal<ProductResponse | null>(null);
  protected readonly brands = signal<BrandResponse[]>([]);
  protected readonly categories = signal<ProductCategoryResponse[]>([]);
  protected readonly attributes = signal<ProductAttributeResponse[]>([]);
  protected readonly languages = signal<string[]>(['it']);
  protected readonly defaultLanguage = signal('it');
  protected readonly chosen = signal<Set<string>>(new Set());
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected draft: ProductDraft = emptyDraft(['it']);
  protected variantDrafts: Record<string, VariantDraft> = {};
  protected generatePrice: number | null = null;

  ngOnInit(): void {
    forkJoin([
      this.settingsApi.catalogSettingsGet(),
      this.brandsApi.brandList(),
      this.categoriesApi.productCategoryList(),
      this.attributesApi.productAttributeList(),
    ]).subscribe({
      next: ([settings, brands, categories, attributes]) => {
        this.languages.set(settings.languages);
        this.defaultLanguage.set(settings.defaultLanguage);
        this.brands.set(brands);
        this.categories.set(categories);
        this.attributes.set(attributes);
        if (!this.product()) {
          this.draft = emptyDraft(settings.languages);
        } else {
          this.load(this.product()!);
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    const id = this.productId();
    if (id) {
      this.products.productGet({ id }).subscribe({
        next: (p) => this.load(p),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
    }
  }

  protected canSave(): boolean {
    // Un prodotto esistente non ancora caricato non deve diventare un prodotto nuovo.
    if (this.productId() && !this.product()) {
      return false;
    }
    return (
      !!this.draft.code.trim() && !!this.draft.translations[this.defaultLanguage()]?.title.trim()
    );
  }

  protected valuesOf(variant: VariantResponse): string {
    return variant.values.map((v) => v.value).join(' / ') || 'Predefinita';
  }

  protected toggleCategory(id: string): void {
    const ids = this.draft.categoryIds;
    this.draft.categoryIds = ids.includes(id) ? ids.filter((c) => c !== id) : [...ids, id];
  }

  protected toggleValue(id: string): void {
    this.chosen.update((set) => {
      const next = new Set(set);
      if (!next.delete(id)) {
        next.add(id);
      }
      return next;
    });
  }

  protected save(): void {
    const current = this.product();
    const body: ProductRequest = {
      code: this.draft.code.trim(),
      type: this.draft.type,
      brandId: this.draft.brandId ?? undefined,
      vatRate: this.draft.vatRate,
      categoryIds: this.draft.categoryIds,
      translations: Object.entries(this.draft.translations)
        .filter(([, t]) => t.title.trim())
        .map(([language, t]) => ({
          language,
          title: t.title.trim(),
          description: t.description.trim() || null,
        })),
      price: current ? undefined : (this.draft.price ?? undefined),
      barcode: current ? undefined : this.draft.barcode.trim() || undefined,
    };
    const call = current
      ? this.products.productUpdate({ id: current.id, body })
      : this.products.productCreate({ body });
    this.run(call, 'Prodotto salvato.', (p) => this.saved.emit(p));
  }

  protected changeStatus(product: ProductResponse, status: ProductResponse['status']): void {
    this.run(
      this.products.productChangeStatus({ id: product.id, body: { status } }),
      `Stato: ${PRODUCT_STATUS_LABELS[status].toLowerCase()}.`,
      undefined,
      true,
    );
  }

  protected generate(product: ProductResponse): void {
    const attributes = this.attributes()
      .map((a) => ({
        attributeId: a.id,
        valueIds: a.values.filter((v) => this.chosen().has(v.id)).map((v) => v.id),
      }))
      .filter((s) => s.valueIds.length > 0);
    this.run(
      this.products.productGenerateVariants({
        id: product.id,
        body: { attributes, price: this.generatePrice ?? 0 },
      }),
      'Varianti generate.',
      () => this.chosen.set(new Set()),
      true,
    );
  }

  protected saveVariant(variant: VariantResponse): void {
    const product = this.product();
    const draft = this.variantDrafts[variant.id];
    if (!product || !draft) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    const body = {
      code: draft.code.trim(),
      barcode: draft.barcode.trim() || undefined,
      price: draft.price,
      active: draft.active,
      weightGrams:
        draft.weightGrams === null || String(draft.weightGrams) === ''
          ? undefined
          : Number(draft.weightGrams),
    };
    this.products.productUpdateVariant({ id: product.id, variantId: variant.id, body }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.notice.set('Variante salvata.');
        this.load(
          {
            ...product,
            variants: product.variants.map((v) => (v.id === updated.id ? updated : v)),
          },
          true,
          updated.id,
        );
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private run(
    call: ReturnType<CatalogoProdottiService['productGet']>,
    notice: string,
    after?: (p: ProductResponse) => void,
    keepEdits = false,
  ): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    call.subscribe({
      next: (p) => {
        this.busy.set(false);
        this.notice.set(notice);
        this.load(p, keepEdits);
        after?.(p);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  /**
   * Mostra il prodotto. Con {@code keepEdits} le modifiche non salvate del modulo e delle righe
   * variante restano, tranne la riga {@code refreshed} appena salvata.
   */
  private load(product: ProductResponse, keepEdits = false, refreshed?: string): void {
    this.product.set(product);
    if (keepEdits) {
      const previous = this.variantDrafts;
      this.variantDrafts = Object.fromEntries(
        product.variants.map((v) => [
          v.id,
          v.id !== refreshed && previous[v.id] ? previous[v.id] : variantDraft(v),
        ]),
      );
      return;
    }
    const translations = emptyDraft(this.languages()).translations;
    for (const t of product.translations) {
      translations[t.language] = { title: t.title, description: t.description ?? '' };
    }
    this.draft = {
      code: product.code,
      type: product.type,
      brandId: product.brandId ?? null,
      vatRate: product.vatRate,
      categoryIds: [...product.categoryIds],
      translations,
      price: null,
      barcode: '',
    };
    this.variantDrafts = Object.fromEntries(product.variants.map((v) => [v.id, variantDraft(v)]));
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}

function variantDraft(v: VariantResponse): VariantDraft {
  return {
    code: v.code,
    barcode: v.barcode ?? '',
    price: v.price,
    active: v.active,
    weightGrams: v.weightGrams,
  };
}
