import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ShopProduct, ShopProductPage } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { Icon } from '@shared/ui/icon/icon';
import { Subject, catchError, of, switchMap, timer } from 'rxjs';
import { ShopState } from './shop.state';

const MIN_LENGTH = 2;
const MAX_SUGGESTIONS = 6;
/** Pausa nella scrittura prima di chiedere i suggerimenti al server. */
const PAUSE_MS = 250;

interface Suggestion {
  link: string[];
  image: string | null;
  /** Titolo diviso attorno al testo cercato, da evidenziare. */
  title: { before: string; match: string; after: string };
  brand: string | null;
  price: string;
  fromPrice: boolean;
}

/**
 * Ricerca nella testata del negozio: mentre si scrive propone qualche prodotto con foto e prezzo.
 * Si usa anche da tastiera (frecce, Invio, Esc); Invio senza una scelta apre tutti i risultati.
 */
@Component({
  selector: 'app-shop-search',
  imports: [FormsModule, RouterLink, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(focusout)': 'leave($event)' },
  template: `
    <form role="search" (ngSubmit)="search()">
      <app-icon name="search" />
      <input
        name="q"
        type="search"
        role="combobox"
        [attr.aria-label]="shop.t('Cerca nel negozio')"
        aria-autocomplete="list"
        aria-controls="suggerimenti"
        [attr.aria-expanded]="expanded()"
        [attr.aria-activedescendant]="active() >= 0 ? 'suggerimento-' + active() : null"
        [placeholder]="shop.t('Cerca un prodotto')"
        autocomplete="off"
        [ngModel]="query()"
        (ngModelChange)="suggest($event)"
        (focus)="suggest(query())"
        (keydown)="onKey($event)"
      />
    </form>
    <p class="sr-only" role="status">
      @if (expanded()) {
        {{ total() ? shop.t('{0} prodotti trovati', total()) : shop.t('Nessun prodotto trovato') }}
      }
    </p>
    <!-- Il mousedown non toglie il fuoco al campo: il pannello resta aperto fino al clic. -->
    <div
      id="suggerimenti"
      class="panel"
      role="listbox"
      [attr.aria-label]="shop.t('Prodotti suggeriti')"
      [hidden]="!expanded()"
      (mousedown)="$event.preventDefault()"
    >
      @for (s of suggestions(); track s.link[2]; let i = $index) {
        <a
          class="option"
          role="option"
          tabindex="-1"
          [id]="'suggerimento-' + i"
          [class.active]="active() === i"
          [attr.aria-selected]="active() === i"
          [routerLink]="s.link"
          (click)="reset()"
        >
          @if (s.image) {
            <img [src]="s.image" alt="" />
          } @else {
            <span class="placeholder"><app-icon name="image" /></span>
          }
          <span class="text">
            <span class="title"
              >{{ s.title.before }}<mark>{{ s.title.match }}</mark
              >{{ s.title.after }}</span
            >
            @if (s.brand) {
              <span class="brand">{{ s.brand }}</span>
            }
          </span>
          <span class="price">{{ s.fromPrice ? shop.t('da') + ' ' : '' }}{{ s.price }}</span>
        </a>
      } @empty {
        <p class="none">{{ shop.t('Nessun prodotto trovato.') }}</p>
      }
      @if (total() > suggestions().length) {
        <a
          class="option all"
          role="option"
          tabindex="-1"
          [id]="'suggerimento-' + suggestions().length"
          [class.active]="active() === suggestions().length"
          [attr.aria-selected]="active() === suggestions().length"
          [routerLink]="[shop.base, 'search']"
          [queryParams]="{ q: query().trim() }"
          (click)="close()"
        >
          {{ shop.t('Vedi tutti i {0} risultati', total()) }}
        </a>
      }
    </div>
  `,
  styles: `
    :host {
      position: relative;
      display: block;
    }
    form {
      position: relative;
    }
    form app-icon {
      position: absolute;
      top: 50%;
      left: 0.75rem;
      transform: translateY(-50%);
      color: var(--color-muted);
      font-size: 1.1rem;
      pointer-events: none;
    }
    input[type='search'] {
      padding-left: 2.4rem;
      border-color: transparent;
      background: color-mix(in srgb, var(--color-text) 5%, var(--color-surface));
    }
    .sr-only {
      position: absolute;
      width: 1px;
      height: 1px;
      margin: 0;
      overflow: hidden;
      clip-path: inset(50%);
      white-space: nowrap;
    }
    .panel {
      position: absolute;
      z-index: 10;
      top: calc(100% + 0.4rem);
      left: 0;
      right: 0;
      max-height: min(32rem, 70vh);
      overflow-y: auto;
      padding: 0.35rem;
      background: var(--color-surface);
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
      box-shadow: 0 12px 28px rgb(15 23 28 / 12%);
    }
    .panel[hidden] {
      display: none;
    }
    .option {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.4rem 0.5rem;
      border-radius: calc(var(--radius) * 0.75);
      color: inherit;
      text-decoration: none;
    }
    .option:hover,
    .option.active {
      background: var(--color-hover);
    }
    .option.active {
      box-shadow: inset 0 0 0 2px var(--color-primary);
    }
    img,
    .placeholder {
      flex: none;
      width: 3rem;
      height: 3rem;
      border-radius: calc(var(--radius) * 0.75);
      object-fit: cover;
      background: color-mix(in srgb, var(--color-text) 4%, var(--color-surface));
    }
    .placeholder {
      display: grid;
      place-items: center;
      color: color-mix(in srgb, var(--color-text) 28%, transparent);
      font-size: 1.4rem;
    }
    .text {
      flex: 1;
      min-width: 0;
      display: grid;
      line-height: 1.35;
    }
    .title {
      overflow-wrap: anywhere;
    }
    mark {
      background: none;
      color: inherit;
      font-weight: 700;
    }
    .brand {
      color: var(--color-muted);
      font-size: 0.85rem;
    }
    .price {
      flex: none;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }
    .all {
      justify-content: center;
      min-height: 2.75rem;
      color: var(--color-primary);
      font-weight: 500;
    }
    .none {
      margin: 0;
      padding: 0.75rem 0.5rem;
      color: var(--color-muted);
    }
  `,
})
export class ShopSearch {
  protected readonly shop = inject(ShopState);
  private readonly api = inject(NegozioOnlineService);
  private readonly router = inject(Router);
  private readonly requests = new Subject<string>();

  protected readonly query = signal('');
  /** Posizione scelta con le frecce, -1 se nessuna; dopo i prodotti c'è "Vedi tutti". */
  protected readonly active = signal(-1);
  private readonly open = signal(false);
  private readonly found = signal<{ text: string; page: ShopProductPage } | null>(null);

  protected readonly expanded = computed(() => this.open() && this.found() !== null);
  protected readonly total = computed(() => this.found()?.page.total ?? 0);
  protected readonly suggestions = computed<Suggestion[]>(() => {
    const found = this.found();
    return found ? found.page.items.map((p) => this.toSuggestion(p, found.text)) : [];
  });

  constructor() {
    this.requests
      .pipe(
        // Ogni lettera annulla la richiesta precedente: una risposta lenta non copre quella nuova.
        switchMap((text) =>
          text.length < MIN_LENGTH
            ? of(null)
            : timer(PAUSE_MS).pipe(
                switchMap(() =>
                  this.api.publicShopProducts({
                    q: text,
                    language: this.shop.language(),
                    currency: this.shop.currency(),
                    size: MAX_SUGGESTIONS,
                  }),
                ),
                switchMap((page) => of({ text, page })),
                // I suggerimenti sono un aiuto: se mancano, la ricerca con Invio funziona lo stesso.
                catchError(() => of(null)),
              ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((found) => {
        this.found.set(found);
        this.active.set(-1);
      });
  }

  protected suggest(query: string): void {
    this.query.set(query);
    this.active.set(-1);
    this.open.set(true);
    this.requests.next(query.trim());
  }

  protected search(): void {
    const q = this.query().trim();
    if (q) {
      this.close();
      void this.router.navigate([this.shop.base, 'search'], { queryParams: { q } });
    }
  }

  protected onKey(event: KeyboardEvent): void {
    if (!this.expanded()) {
      return;
    }
    const suggestions = this.suggestions();
    const count = suggestions.length + (this.total() > suggestions.length ? 1 : 0);
    const active = this.active();
    if (event.key === 'ArrowDown') {
      this.active.set(active + 1 < count ? active + 1 : -1);
    } else if (event.key === 'ArrowUp') {
      this.active.set(active < 0 ? count - 1 : active - 1);
    } else if (event.key === 'Escape') {
      this.close();
    } else if (event.key === 'Enter' && active >= 0 && active < suggestions.length) {
      void this.router.navigate(suggestions[active].link);
      this.reset();
    } else {
      return;
    }
    event.preventDefault();
  }

  protected leave(event: FocusEvent): void {
    if (!(event.currentTarget as HTMLElement).contains(event.relatedTarget as Node | null)) {
      this.close();
    }
  }

  /** Scelto un prodotto, il campo torna vuoto per la ricerca successiva. */
  protected reset(): void {
    this.query.set('');
    this.close();
  }

  protected close(): void {
    this.open.set(false);
    this.active.set(-1);
  }

  private toSuggestion(product: ShopProduct, text: string): Suggestion {
    const at = product.title.toLowerCase().indexOf(text.toLowerCase());
    const start = at < 0 ? product.title.length : at;
    const end = at < 0 ? start : at + text.length;
    return {
      link: [this.shop.base, 'p', product.code, product.slug],
      image: (product.images.find((i) => !i.variantId) ?? product.images[0])?.url ?? null,
      title: {
        before: product.title.slice(0, start),
        match: product.title.slice(start, end),
        after: product.title.slice(end),
      },
      brand: product.brand,
      price: this.shop.format(product.priceFrom),
      fromPrice: product.variants.length > 1,
    };
  }
}
