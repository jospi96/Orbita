import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  effect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { ShopProduct } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { ThemeService } from '@core/theme/theme.service';
import { ShopCard } from './shop-card';
import { ShopState } from './shop.state';

/** Ogni quanto lo slider di "Dicono di noi" scorre da solo. */
const SLIDE_EVERY_MS = 6000;

/**
 * Home del negozio: copertina con l'immagine dell'insegna (o il suo nome), categorie, prodotti e
 * "Dicono di noi" in uno slider che mostra quattro opinioni alla volta.
 */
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
        @if (sf.heroImageUrl) {
          <h1 class="hero-image"><img [src]="sf.heroImageUrl" [alt]="sf.name" /></h1>
        } @else {
          <h1>{{ sf.name }}</h1>
        }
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
          <div class="slider">
            @if (sf.testimonials.length > 4) {
              <button
                type="button"
                class="nav prev"
                [attr.aria-label]="sf.language === 'it' ? 'Opinioni precedenti' : 'Previous'"
                (click)="slide(-1)"
              >
                ‹
              </button>
            }
            <div
              #track
              class="quotes"
              tabindex="0"
              [attr.aria-label]="sf.language === 'it' ? 'Dicono di noi' : 'What people say'"
              (mouseenter)="paused = true"
              (mouseleave)="paused = false"
              (focusin)="paused = true"
              (focusout)="paused = false"
            >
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
            @if (sf.testimonials.length > 4) {
              <button
                type="button"
                class="nav next"
                [attr.aria-label]="sf.language === 'it' ? 'Opinioni successive' : 'Next'"
                (click)="slide(1)"
              >
                ›
              </button>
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
    .hero-image {
      background: none;
      padding: 0;
    }
    .hero-image img {
      display: block;
      max-width: min(100%, 32rem);
      max-height: 12rem;
      object-fit: contain;
    }
    .slider {
      position: relative;
    }
    /* Quattro opinioni alla volta (due su tablet, una su telefono); si scorre anche col dito. */
    .quotes {
      --per-view: 4;
      --gap: 1rem;
      display: flex;
      gap: var(--gap);
      overflow-x: auto;
      scroll-snap-type: x mandatory;
      scroll-behavior: smooth;
      scrollbar-width: none;
    }
    .quotes::-webkit-scrollbar {
      display: none;
    }
    @media (max-width: 64rem) {
      .quotes {
        --per-view: 2;
      }
    }
    @media (max-width: 36rem) {
      .quotes {
        --per-view: 1;
      }
    }
    .nav {
      position: absolute;
      top: 50%;
      z-index: 1;
      width: 2.2rem;
      height: 2.2rem;
      border: none;
      border-radius: 50%;
      background: var(--color-primary);
      color: var(--color-on-primary);
      font-size: 1.4rem;
      line-height: 1;
      cursor: pointer;
      transform: translateY(-50%);
    }
    .prev {
      left: -0.8rem;
    }
    .next {
      right: -0.8rem;
    }
    blockquote {
      flex: 0 0 calc((100% - (var(--per-view) - 1) * var(--gap)) / var(--per-view));
      box-sizing: border-box;
      scroll-snap-align: start;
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
  private readonly track = viewChild<ElementRef<HTMLElement>>('track');
  /** Lo slider si ferma mentre il cliente ci passa sopra o lo usa da tastiera. */
  protected paused = false;

  constructor() {
    const timer = setInterval(() => {
      if (!this.paused) {
        this.slide(1);
      }
    }, SLIDE_EVERY_MS);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));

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

  /** Scorre di una pagina (quattro opinioni); in fondo riparte dall'inizio, all'inizio va in fondo. */
  protected slide(direction: 1 | -1): void {
    const el = this.track()?.nativeElement;
    if (!el || el.scrollWidth <= el.clientWidth) {
      return;
    }
    const end = el.scrollWidth - el.clientWidth;
    const atEnd = el.scrollLeft >= end - 2;
    const atStart = el.scrollLeft <= 2;
    if (direction > 0 && atEnd) {
      el.scrollTo({ left: 0 });
    } else if (direction < 0 && atStart) {
      el.scrollTo({ left: end });
    } else {
      el.scrollBy({ left: direction * el.clientWidth });
    }
  }

  protected topCategories() {
    return (this.shop.storefront()?.categories ?? []).filter((c) => !c.parentId);
  }
}
