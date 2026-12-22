import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ShopProduct, ShopVariant } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { Alert } from '@shared/ui/alert/alert';
import { Icon } from '@shared/ui/icon/icon';
import { Stars } from '@shared/ui/stars/stars';
import { ShopReviews } from './shop-reviews';
import { ShopText } from './shop-texts';
import { ShopState } from './shop.state';

const STOCK_LABELS: Record<ShopVariant['availability'], ShopText> = {
  IN_STOCK: 'Disponibile',
  LOW_STOCK: 'Ultimi pezzi',
  BACKORDER: 'Su ordinazione',
  OUT_OF_STOCK: 'Esaurito',
};

/** Scheda prodotto: foto, scelta delle opzioni (taglia, colore...), disponibilita' e carrello. */
@Component({
  selector: 'app-shop-product',
  imports: [FormsModule, RouterLink, Alert, Icon, ShopReviews, Stars],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (product(); as p) {
      <div class="product">
        <div class="gallery">
          @if (photos().length) {
            <img
              class="main"
              [src]="photos()[photo()].url"
              [alt]="photos()[photo()].alt ?? p.title"
            />
            @if (photos().length > 1) {
              <div class="thumbs">
                @for (img of photos(); track img.url; let i = $index) {
                  <button
                    type="button"
                    [attr.aria-label]="'Foto ' + (i + 1)"
                    (click)="photo.set(i)"
                  >
                    <img [src]="img.url" alt="" />
                  </button>
                }
              </div>
            }
          } @else {
            <div class="main placeholder" role="img" [attr.aria-label]="p.title">
              <app-icon name="image" />
            </div>
          }
        </div>
        <div class="buy stack">
          <div>
            @if (p.brand) {
              <div class="muted">{{ p.brand }}</div>
            }
            <h1>{{ p.title }}</h1>
            @if (p.rating) {
              <div>
                <app-stars [rating]="p.rating" [outOf]="shop.t('stelle su 5')" />
                <span class="muted"
                  >{{ p.reviewCount }}
                  {{ p.reviewCount === 1 ? shop.t('recensione') : shop.t('recensioni') }}</span
                >
              </div>
            }
          </div>
          <div class="price">{{ price() }}</div>
          @for (attr of attributes(); track attr.id) {
            <label class="field">
              {{ attr.name }}
              <select [ngModel]="choice()[attr.id]" (ngModelChange)="choose(attr.id, $event)">
                @for (v of attr.values; track v.id) {
                  <option [value]="v.id">{{ v.value }}</option>
                }
              </select>
            </label>
          }
          @if (variant(); as v) {
            <div class="stock" [class.out]="v.availability === 'OUT_OF_STOCK'">
              {{ shop.t(stockLabels[v.availability]) }} <span class="muted">· {{ v.code }}</span>
            </div>
            <div class="row">
              <label class="field qty">
                {{ shop.t('Quantità') }}
                <input type="number" min="1" max="99" [(ngModel)]="quantity" />
              </label>
              <button
                class="btn btn--primary"
                type="button"
                [disabled]="busy() || v.availability === 'OUT_OF_STOCK'"
                (click)="add(v)"
              >
                {{ shop.t('Aggiungi al carrello') }}
              </button>
            </div>
          } @else {
            <app-alert>{{ shop.t('Questa combinazione non è disponibile.') }}</app-alert>
          }
          @if (added()) {
            <app-alert tone="success">
              {{ shop.t('Aggiunto al carrello.') }}
              <a [routerLink]="[shop.base, 'cart']">{{ shop.t('Vai al carrello') }}</a>
            </app-alert>
          }
          @if (p.description) {
            <p class="description">{{ p.description }}</p>
          }
        </div>
      </div>
      @if (p.reviewCount) {
        <app-shop-reviews [code]="p.code" [rating]="p.rating" />
      }
    }
  `,
  styles: `
    .product {
      display: grid;
      grid-template-columns: minmax(0, 1.1fr) minmax(0, 1fr);
      gap: clamp(1.5rem, 5vw, 4rem);
    }
    @media (max-width: 760px) {
      .product {
        grid-template-columns: 1fr;
      }
    }
    .main {
      width: 100%;
      aspect-ratio: 1;
      object-fit: cover;
      border-radius: var(--radius);
      display: block;
    }
    .placeholder {
      display: grid;
      place-items: center;
      background: color-mix(in srgb, var(--color-text) 4%, var(--color-surface));
      color: color-mix(in srgb, var(--color-text) 25%, transparent);
    }
    .placeholder app-icon {
      font-size: 5rem;
    }
    h1 {
      margin: 0.15rem 0 0;
      font-size: clamp(1.6rem, 3vw, 2.1rem);
    }
    .thumbs {
      display: flex;
      gap: 0.5rem;
      margin-top: 0.5rem;
    }
    .thumbs button {
      padding: 0;
      border: 1px solid color-mix(in srgb, var(--color-text) 20%, transparent);
      background: none;
      width: 4rem;
      border-radius: var(--radius);
      overflow: hidden;
      cursor: pointer;
    }
    .thumbs img {
      width: 100%;
      display: block;
    }
    .stack {
      display: grid;
      gap: 0.9rem;
      align-content: start;
    }
    .price {
      font-size: 1.5rem;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }
    .buy {
      gap: 1.25rem;
    }
    .buy .btn--primary {
      flex: 1;
      max-width: 22rem;
      min-height: 3rem;
    }
    .qty input[type='number'] {
      width: 5rem;
      min-height: 3rem;
    }
    .stock {
      color: var(--color-success);
      font-weight: 500;
    }
    .stock.out {
      color: var(--color-danger);
    }
    .description {
      margin: 0;
      padding-top: 1.25rem;
      border-top: 1px solid var(--color-border);
      white-space: pre-line;
    }
  `,
})
export class ShopProductPage {
  protected readonly shop = inject(ShopState);
  private readonly api = inject(NegozioOnlineService);

  readonly code = input.required<string>();

  protected readonly stockLabels = STOCK_LABELS;
  protected readonly product = signal<ShopProduct | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly added = signal(false);
  protected readonly photo = signal(0);
  /** Valore scelto per ogni attributo: id attributo -> id valore. */
  protected readonly choice = signal<Record<string, string>>({});
  protected quantity = 1;

  /** Attributi del prodotto con i valori che compaiono nelle varianti, nell'ordine delle varianti. */
  protected readonly attributes = computed(() => {
    const byAttribute = new Map<
      string,
      { id: string; name: string; values: Map<string, string> }
    >();
    for (const variant of this.product()?.variants ?? []) {
      for (const option of variant.options) {
        const entry = byAttribute.get(option.attributeId) ?? {
          id: option.attributeId,
          name: option.attribute,
          values: new Map<string, string>(),
        };
        entry.values.set(option.valueId, option.value);
        byAttribute.set(option.attributeId, entry);
      }
    }
    return [...byAttribute.values()].map((a) => ({
      id: a.id,
      name: a.name,
      values: [...a.values].map(([id, value]) => ({ id, value })),
    }));
  });

  protected readonly variant = computed<ShopVariant | undefined>(() => {
    const choice = this.choice();
    return this.product()?.variants.find((v) =>
      v.options.every((o) => choice[o.attributeId] === o.valueId),
    );
  });

  protected readonly price = computed(() => {
    const variant = this.variant();
    const product = this.product();
    return variant
      ? this.shop.format(variant.price)
      : product
        ? this.shop.format(product.priceFrom)
        : '';
  });

  /** Foto della variante scelta per prime, poi quelle comuni. */
  protected readonly photos = computed(() => {
    const images = this.product()?.images ?? [];
    const id = this.variant()?.id;
    return [...images.filter((i) => i.variantId === id), ...images.filter((i) => !i.variantId)];
  });

  constructor() {
    effect(() => {
      const sf = this.shop.storefront();
      if (!sf) {
        return;
      }
      this.api
        .publicShopProduct({ code: this.code(), language: sf.language, currency: sf.currency })
        .subscribe({
          next: (product) => {
            this.error.set(null);
            this.product.set(product);
            const first = product.variants[0];
            this.choice.set(
              Object.fromEntries((first?.options ?? []).map((o) => [o.attributeId, o.valueId])),
            );
          },
          error: (e: unknown) => this.error.set(this.shop.problem(e)),
        });
    });
  }

  protected choose(attributeId: string, valueId: string): void {
    this.choice.update((c) => ({ ...c, [attributeId]: valueId }));
    this.photo.set(0);
    this.added.set(false);
  }

  protected add(variant: ShopVariant): void {
    this.busy.set(true);
    this.added.set(false);
    this.error.set(null);
    const quantity = Math.max(1, Math.floor(this.quantity));
    const current = this.shop.cart()?.lines.find((l) => l.variantId === variant.id)?.quantity ?? 0;
    this.shop.setLine(variant.id, current + quantity).subscribe({
      next: () => {
        this.busy.set(false);
        this.added.set(true);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(this.shop.problem(e));
      },
    });
  }
}
