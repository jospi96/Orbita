import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ShopProduct } from '@core/api/generated/models';
import { ShopState } from './shop.state';

/** Scheda di un prodotto negli elenchi: foto (o immagine generica), titolo e "da" prezzo. */
@Component({
  selector: 'app-shop-card',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <a class="card-link" [routerLink]="[shop.base, 'p', product().code, product().slug]">
      @if (image(); as url) {
        <img [src]="url" [alt]="product().title" loading="lazy" />
      } @else {
        <div class="placeholder" role="img" [attr.aria-label]="product().title">🛍️</div>
      }
      <div class="info">
        <span class="title">{{ product().title }}</span>
        @if (product().brand) {
          <span class="brand">{{ product().brand }}</span>
        }
        <span class="price">
          @if (product().variants.length > 1) {
            da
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
      background: var(--color-surface);
      border-radius: var(--radius);
      overflow: hidden;
      border: 1px solid color-mix(in srgb, var(--color-text) 12%, transparent);
    }
    .card-link:hover {
      border-color: var(--color-primary);
    }
    img,
    .placeholder {
      width: 100%;
      aspect-ratio: 1;
      object-fit: cover;
      display: block;
    }
    .placeholder {
      display: grid;
      place-items: center;
      font-size: 3rem;
      background: color-mix(in srgb, var(--color-primary) 10%, var(--color-surface));
    }
    .info {
      display: grid;
      gap: 0.2rem;
      padding: 0.7rem 0.8rem;
    }
    .title {
      font-weight: 600;
    }
    .brand {
      font-size: 0.85em;
      opacity: 0.7;
    }
    .price {
      color: var(--color-primary);
      font-weight: 700;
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
