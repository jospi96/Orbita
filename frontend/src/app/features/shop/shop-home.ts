import { ChangeDetectionStrategy, Component, effect, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ShopProduct } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { ThemeService } from '@core/theme/theme.service';
import { ShopCard } from './shop-card';
import { ShopState } from './shop.state';

/** Home del negozio: copertina, categorie, prodotti, "Dicono di noi". */
@Component({
  selector: 'app-shop-home',
  imports: [RouterLink, ShopCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (shop.storefront(); as sf) {
      <section
        class="hero"
        [style.background-image]="theme.coverUrl() ? 'url(' + theme.coverUrl() + ')' : null"
      >
        <h1>{{ sf.name }}</h1>
      </section>
      @if (topCategories().length) {
        <section>
          <h2>Categorie</h2>
          <div class="chips">
            @for (c of topCategories(); track c.id) {
              <a class="chip" [routerLink]="[shop.base, 'c', c.id, c.slug]">{{ c.name }}</a>
            }
          </div>
        </section>
      }
      <section>
        <h2>{{ sf.language === 'it' ? 'In vetrina' : 'Featured' }}</h2>
        <div class="grid">
          @for (p of products(); track p.id) {
            <app-shop-card [product]="p" />
          } @empty {
            <p class="muted">Nessun prodotto in vendita al momento.</p>
          }
        </div>
      </section>
      @if (sf.testimonials.length) {
        <section>
          <h2>{{ sf.language === 'it' ? 'Dicono di noi' : 'What people say' }}</h2>
          <div class="quotes">
            @for (t of sf.testimonials; track t.author + t.body) {
              <blockquote>
                @if (t.rating) {
                  <div class="stars" [attr.aria-label]="t.rating + ' stelle su 5'">
                    {{ '★'.repeat(t.rating) }}{{ '☆'.repeat(5 - t.rating) }}
                  </div>
                }
                <p>{{ t.body }}</p>
                <footer>
                  — <strong>{{ t.author }}</strong>
                  @if (t.role) {
                    , {{ t.role }}
                  }
                </footer>
              </blockquote>
            }
          </div>
        </section>
      }
    }
  `,
  styles: `
    section {
      margin-bottom: 2rem;
    }
    .hero {
      display: grid;
      place-items: center;
      min-height: 14rem;
      border-radius: var(--radius);
      background: color-mix(in srgb, var(--color-primary) 18%, var(--color-surface)) center / cover;
    }
    .hero h1 {
      margin: 0;
      padding: 0.5rem 1.2rem;
      background: color-mix(in srgb, var(--color-surface) 85%, transparent);
      border-radius: var(--radius);
    }
    .chips {
      display: flex;
      flex-wrap: wrap;
      gap: 0.6rem;
    }
    .chip {
      padding: 0.45rem 1rem;
      border-radius: 999px;
      background: var(--color-surface);
      border: 1px solid var(--color-primary);
      color: var(--color-primary);
      text-decoration: none;
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(12rem, 1fr));
      gap: 1rem;
    }
    .quotes {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(16rem, 1fr));
      gap: 1rem;
    }
    blockquote {
      margin: 0;
      padding: 1rem 1.2rem;
      background: var(--color-surface);
      border-left: 4px solid var(--color-primary);
      border-radius: var(--radius);
    }
    blockquote p {
      margin: 0.4rem 0;
    }
    .stars {
      color: var(--color-primary);
      letter-spacing: 0.1em;
    }
    .muted {
      opacity: 0.7;
    }
  `,
})
export class ShopHome {
  protected readonly shop = inject(ShopState);
  protected readonly theme = inject(ThemeService);
  private readonly api = inject(NegozioOnlineService);
  protected readonly products = signal<ShopProduct[]>([]);

  constructor() {
    effect(() => {
      const sf = this.shop.storefront();
      if (!sf) {
        return;
      }
      this.api
        .publicShopProducts({
          language: sf.language,
          currency: sf.currency,
          sort: 'NEWEST',
          size: 8,
        })
        .subscribe({ next: (page) => this.products.set(page.items) });
    });
  }

  protected topCategories() {
    return (this.shop.storefront()?.categories ?? []).filter((c) => !c.parentId);
  }
}
