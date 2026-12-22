import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  computed,
  effect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { ShopProduct } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { ThemeService } from '@core/theme/theme.service';
import { QuestionsChat } from '@shared/components/questions-chat/questions-chat';
import { Icon } from '@shared/ui/icon/icon';
import { ShopAccountState } from './shop-account.state';
import { ShopCard } from './shop-card';
import { ShopState } from './shop.state';

/** Ogni quanto lo slider di "Dicono di noi" scorre da solo. */
const SLIDE_EVERY_MS = 6000;

/**
 * Home del negozio: copertina con l'immagine dell'insegna (o il suo nome), categorie, prodotti e
 * "Dicono di noi" in uno slider che mostra quattro opinioni alla volta; in fondo la chat "Domande".
 */
@Component({
  selector: 'app-shop-home',
  imports: [RouterLink, ShopCard, Icon, QuestionsChat],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (shop.storefront(); as sf) {
      <section
        class="hero"
        [class.hero--cover]="theme.coverUrl()"
        [style.background-image]="theme.coverUrl() ? 'url(' + theme.coverUrl() + ')' : null"
      >
        @if (sf.heroImageUrl) {
          <h1 class="hero-image"><img [src]="sf.heroImageUrl" [alt]="sf.name" /></h1>
        } @else {
          <h1>{{ sf.name }}</h1>
        }
        <a class="btn btn--primary" [routerLink]="[shop.base, 'search']">
          {{ shop.t('Vedi tutti i prodotti') }}
        </a>
      </section>
      @if (topCategories().length) {
        <section>
          <h2>{{ shop.t('Categorie') }}</h2>
          <div class="chips">
            @for (c of topCategories(); track c.id) {
              <a class="chip" [routerLink]="[shop.base, 'c', c.id, c.slug]">{{ c.name }}</a>
            }
          </div>
        </section>
      }
      <section>
        <h2>{{ shop.t('In vetrina') }}</h2>
        <div class="grid">
          @for (p of products(); track p.id) {
            <app-shop-card [product]="p" />
          } @empty {
            @if (products()) {
              <p class="muted">{{ shop.t('Nessun prodotto in vendita al momento.') }}</p>
            }
          }
        </div>
      </section>
      @if (sf.testimonials.length) {
        <section>
          <h2>{{ shop.t('Dicono di noi') }}</h2>
          <div class="slider">
            @if (sf.testimonials.length > 4) {
              <button
                type="button"
                class="nav prev"
                [attr.aria-label]="shop.t('Opinioni precedenti')"
                (click)="slide(-1)"
              >
                <app-icon name="chevron-left" />
              </button>
            }
            <div
              #track
              class="quotes"
              tabindex="0"
              [attr.aria-label]="shop.t('Dicono di noi')"
              (mouseenter)="paused = true"
              (mouseleave)="paused = false"
              (focusin)="paused = true"
              (focusout)="paused = false"
            >
              @for (t of sf.testimonials; track t.author + t.body) {
                <blockquote>
                  @if (t.rating) {
                    <div class="stars" [attr.aria-label]="t.rating + ' ' + shop.t('stelle su 5')">
                      {{ '★'.repeat(t.rating) }}{{ '☆'.repeat(5 - t.rating) }}
                    </div>
                  }
                  <p>{{ t.body }}</p>
                  <footer>
                    <strong>{{ t.author }}</strong>
                    @if (t.role) {
                      <span class="muted">{{ t.role }}</span>
                    }
                  </footer>
                </blockquote>
              }
            </div>
            @if (sf.testimonials.length > 4) {
              <button
                type="button"
                class="nav next"
                [attr.aria-label]="shop.t('Opinioni successive')"
                (click)="slide(1)"
              >
                <app-icon name="chevron-right" />
              </button>
            }
          </div>
        </section>
      }
      <app-questions-chat
        [customer]="customer()"
        [session]="account.token()"
        [language]="shop.language() ?? 'it'"
        [translate]="translate"
        [problem]="problem"
      />
    }
  `,
  styles: `
    section {
      margin-bottom: 3.5rem;
    }
    h2 {
      margin-bottom: 1.25rem;
      font-size: 1.375rem;
    }
    .hero {
      display: grid;
      gap: 1.5rem;
      align-content: center;
      justify-items: start;
      min-height: 20rem;
      padding: clamp(1.5rem, 5vw, 4rem);
      border-radius: calc(var(--radius) * 1.5);
      background: color-mix(in srgb, var(--color-primary) 10%, var(--color-surface)) center / cover;
    }
    .hero h1 {
      margin: 0;
      font-size: clamp(2.1rem, 5vw, 3.5rem);
      line-height: 1.08;
      letter-spacing: -0.03em;
    }
    /* Sopra una foto il titolo ha un fondo pieno, cosi' si legge con qualsiasi immagine. */
    .hero--cover h1:not(.hero-image) {
      padding: 0.4rem 1rem;
      background: var(--color-surface);
      border-radius: var(--radius);
    }
    .hero-image img {
      display: block;
      max-width: min(100%, 32rem);
      max-height: 12rem;
      object-fit: contain;
    }
    .chips {
      display: flex;
      flex-wrap: wrap;
      gap: 0.6rem;
    }
    .chip {
      padding: 0.6rem 1.1rem;
      border-radius: var(--radius);
      border: 1px solid var(--color-border-strong);
      color: var(--color-text);
      font-weight: 500;
      text-decoration: none;
    }
    .chip:hover {
      border-color: var(--color-primary);
      color: var(--color-primary);
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(15rem, 44%), 1fr));
      gap: 2rem 1.25rem;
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
      display: grid;
      place-items: center;
      width: 2.5rem;
      height: 2.5rem;
      padding: 0;
      border: 1px solid var(--color-border);
      border-radius: 50%;
      background: var(--color-surface);
      box-shadow: 0 4px 12px rgb(15 23 28 / 12%);
      color: var(--color-text);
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
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      scroll-snap-align: start;
      margin: 0;
      padding: 1.25rem;
      border: 1px solid var(--color-border);
      border-radius: calc(var(--radius) * 1.25);
    }
    blockquote p {
      flex: 1;
      margin: 0;
    }
    blockquote footer {
      display: grid;
      font-size: 0.9rem;
    }
    blockquote strong {
      font-weight: 600;
    }
    .stars {
      color: var(--color-warning);
      letter-spacing: 0.1em;
    }
  `,
})
export class ShopHome {
  protected readonly shop = inject(ShopState);
  protected readonly account = inject(ShopAccountState);
  protected readonly theme = inject(ThemeService);
  private readonly api = inject(NegozioOnlineService);
  /** Nullo finché il server non risponde: solo dopo si può dire che non c'è niente in vendita. */
  protected readonly products = signal<ShopProduct[] | null>(null);
  protected readonly translate = this.shop.t.bind(this.shop);
  protected readonly problem = this.shop.problem.bind(this.shop);
  protected readonly customer = computed(() => {
    const account = this.account.account();
    return (
      account && {
        name: `${account.firstName} ${account.lastName}`,
        email: account.email,
      }
    );
  });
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
