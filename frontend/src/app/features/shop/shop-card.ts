import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ShopProduct } from '@core/api/generated/models';
import { Icon } from '@shared/ui/icon/icon';
import { Stars } from '@shared/ui/stars/stars';
import { ShopState } from './shop.state';

/** Scheda di un prodotto negli elenchi: foto (o immagine generica), titolo e "da" prezzo. */
@Component({
  selector: 'app-shop-card',
  imports: [RouterLink, Icon, Stars],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <a class="card-link" [routerLink]="[shop.base, 'p', product().code, product().slug]">
      @if (image(); as url) {
        <img [src]="url" [alt]="product().title" loading="lazy" />
      } @else {
        <div class="placeholder" role="img" [attr.aria-label]="product().title">
          <app-icon name="image" />
        </div>
      }
      <div class="info">
        @if (product().brand) {
          <span class="brand">{{ product().brand }}</span>
        }
        <span class="title">{{ product().title }}</span>
        @if (product().rating; as rating) {
          <span class="rating"
            ><app-stars [rating]="rating" [outOf]="shop.t('stelle su 5')" />
            <span class="muted">({{ product().reviewCount }})</span></span
          >
        }
        <span class="price">
          @if (product().variants.length > 1) {
            {{ shop.t('da') }}
          }
          {{ shop.format(product().priceFrom) }}
        </span>
      </div>
    </a>
  `,
  styles: `
    :host {
      display: block;
    }
    .card-link {
      display: block;
      color: inherit;
      text-decoration: none;
    }
    img,
    .placeholder {
      width: 100%;
      aspect-ratio: 1;
      object-fit: cover;
      display: block;
      border-radius: calc(var(--radius) * 1.25);
      background: color-mix(in srgb, var(--color-text) 4%, var(--color-surface));
    }
    .placeholder {
      display: grid;
      place-items: center;
      color: color-mix(in srgb, var(--color-text) 28%, transparent);
    }
    .placeholder app-icon {
      font-size: 2.75rem;
    }
    .card-link:hover .title {
      color: var(--color-primary);
      text-decoration: underline;
      text-underline-offset: 0.2em;
    }
    .info {
      display: grid;
      gap: 0.15rem;
      padding: 0.8rem 0.1rem 0;
    }
    .title {
      font-weight: 500;
    }
    .brand {
      color: var(--color-muted);
      font-size: 0.85rem;
    }
    .rating {
      font-size: 0.85rem;
    }
    .price {
      margin-top: 0.2rem;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }
  `,
})
export class ShopCard {
  protected readonly shop = inject(ShopState);
  readonly product = input.required<ShopProduct>();
  protected readonly image = computed(
    () => (this.product().images.find((i) => !i.variantId) ?? this.product().images[0])?.url,
  );
}
