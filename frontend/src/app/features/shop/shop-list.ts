import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { PublicFilters, ShopProduct } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { Alert } from '@shared/ui/alert/alert';
import { Icon } from '@shared/ui/icon/icon';
import { ShopCard } from './shop-card';
import { ShopState } from './shop.state';

type Sort = 'TITLE' | 'PRICE_ASC' | 'PRICE_DESC';
const PAGE_SIZE = 12;

/** Prodotti di una categoria o risultati di una ricerca, con filtri e ordinamento. */
@Component({
  selector: 'app-shop-list',
  imports: [FormsModule, ShopCard, Alert, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h1>{{ heading() }}</h1>
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    <div class="layout">
      <button
        type="button"
        class="btn filters-toggle"
        aria-controls="filtri"
        [attr.aria-expanded]="filtersOpen()"
        (click)="filtersOpen.set(!filtersOpen())"
      >
        <app-icon name="sliders" />
        {{ shop.t('Filtri e ordine') }}
      </button>
      <aside
        id="filtri"
        class="filters"
        [class.open]="filtersOpen()"
        [attr.aria-label]="shop.t('Filtri')"
      >
        <label class="field">
          {{ shop.t('Ordina per') }}
          <select name="sort" [ngModel]="sort()" (ngModelChange)="sort.set($event); page.set(0)">
            <option value="TITLE">{{ shop.t('Nome') }}</option>
            <option value="PRICE_ASC">{{ shop.t('Prezzo crescente') }}</option>
            <option value="PRICE_DESC">{{ shop.t('Prezzo decrescente') }}</option>
          </select>
        </label>
        @if (filters(); as f) {
          @if (f.brands.length) {
            <label class="field">
              {{ shop.t('Marchio') }}
              <select
                name="brand"
                [ngModel]="brand()"
                (ngModelChange)="brand.set($event); page.set(0)"
              >
                <option [ngValue]="null">{{ shop.t('Tutti') }}</option>
                @for (b of f.brands; track b.id) {
                  <option [ngValue]="b.id">{{ b.name }}</option>
                }
              </select>
            </label>
          }
          @for (a of f.attributes; track a.id) {
            <fieldset>
              <legend>{{ a.name }}</legend>
              @for (v of a.values; track v.id) {
                <label class="check">
                  <input type="checkbox" [checked]="values().has(v.id)" (change)="toggle(v.id)" />
                  {{ v.value }}
                </label>
              }
            </fieldset>
          }
        }
        <div class="price">
          <label class="field">
            {{ shop.t('Prezzo da') }}
            <input
              type="number"
              min="0"
              name="min"
              [ngModel]="min()"
              (ngModelChange)="min.set($event); page.set(0)"
            />
          </label>
          <label class="field">
            {{ shop.t('a') }}
            <input
              type="number"
              min="0"
              name="max"
              [ngModel]="max()"
              (ngModelChange)="max.set($event); page.set(0)"
            />
          </label>
        </div>
      </aside>
      <section>
        @if (products()) {
          <p class="muted">{{ shop.t('{0} prodotti', total()) }}</p>
        }
        <div class="grid">
          @for (p of products(); track p.id) {
            <app-shop-card [product]="p" />
          } @empty {
            @if (products()) {
              <p class="muted">{{ shop.t('Nessun prodotto trovato.') }}</p>
            }
          }
        </div>
        @if (pages() > 1) {
          <nav class="pager" [attr.aria-label]="shop.t('Pagine')">
            <button
              type="button"
              class="btn"
              [disabled]="page() === 0"
              (click)="page.set(page() - 1)"
            >
              {{ shop.t('Precedente') }}
            </button>
            <span>{{ page() + 1 }} / {{ pages() }}</span>
            <button
              type="button"
              class="btn"
              [disabled]="page() + 1 >= pages()"
              (click)="page.set(page() + 1)"
            >
              {{ shop.t('Successiva') }}
            </button>
          </nav>
        }
      </section>
    </div>
  `,
  styles: `
    .layout {
      display: grid;
      grid-template-columns: 14rem minmax(0, 1fr);
      gap: 2.5rem;
    }
    .filters-toggle {
      display: none;
    }
    .filters {
      display: grid;
      gap: 1.25rem;
      align-content: start;
    }
    legend {
      font-size: 0.875rem;
      font-weight: 500;
    }
    .check {
      display: flex;
      padding: 0.2rem 0;
    }
    .price {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 0.5rem;
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(13rem, 44%), 1fr));
      gap: 2rem 1.25rem;
    }
    @media (max-width: 760px) {
      .layout {
        grid-template-columns: minmax(0, 1fr);
        gap: 1rem;
      }
      .filters-toggle {
        display: inline-flex;
      }
      .filters:not(.open) {
        display: none;
      }
    }
    .pager {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 1rem;
      margin-top: 1.5rem;
    }
  `,
})
export class ShopList {
  protected readonly shop = inject(ShopState);
  private readonly api = inject(NegozioOnlineService);
  private readonly route = inject(ActivatedRoute);

  /** Categoria della rotta {@code c/:category/:slug}; assente nella ricerca. */
  readonly category = input<string | undefined>();
  private readonly query = toSignal(this.route.queryParamMap, { requireSync: true });

  protected readonly sort = signal<Sort>('TITLE');
  protected readonly brand = signal<string | null>(null);
  protected readonly values = signal<ReadonlySet<string>>(new Set());
  protected readonly min = signal<number | null>(null);
  protected readonly max = signal<number | null>(null);
  protected readonly page = signal(0);
  /** Su telefono i filtri partono chiusi, per vedere subito i prodotti. */
  protected readonly filtersOpen = signal(false);
  /** Nullo finché il server non risponde. */
  protected readonly products = signal<ShopProduct[] | null>(null);
  protected readonly total = signal(0);
  protected readonly filters = signal<PublicFilters | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly pages = computed(() => Math.ceil(this.total() / PAGE_SIZE));
  protected readonly heading = computed(() => {
    const q = this.query().get('q');
    if (q) {
      return `Risultati per "${q}"`;
    }
    const id = this.category();
    return (
      this.shop.storefront()?.categories.find((c) => c.id === id)?.name ?? this.shop.t('Prodotti')
    );
  });

  constructor() {
    this.api.publicShopFilters().subscribe({ next: (f) => this.filters.set(f) });
    // Cambia categoria o ricerca: si riparte dalla prima pagina.
    effect(() => {
      this.category();
      this.query();
      untracked(() => this.page.set(0));
    });
    effect(() => {
      const sf = this.shop.storefront();
      if (!sf) {
        return;
      }
      this.api
        .publicShopProducts({
          q: this.query().get('q'),
          category: this.category() ?? null,
          brand: this.brand(),
          values: [...this.values()],
          minPrice: this.min(),
          maxPrice: this.max(),
          sort: this.sort(),
          language: sf.language,
          currency: sf.currency,
          page: this.page(),
          size: PAGE_SIZE,
        })
        .subscribe({
          next: (result) => {
            this.error.set(null);
            this.products.set(result.items);
            this.total.set(result.total);
          },
          error: (e: unknown) => this.error.set(this.shop.problem(e)),
        });
    });
  }

  protected toggle(valueId: string): void {
    const next = new Set(this.values());
    if (!next.delete(valueId)) {
      next.add(valueId);
    }
    this.values.set(next);
    this.page.set(0);
  }
}
