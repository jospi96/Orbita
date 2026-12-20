import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ExchangeRateResponse,
  ProductImageResponse,
  ProductResponse,
} from '@core/api/generated/models';
import { CatalogoVetrinaService, NegozioOnlineGestioneService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/**
 * Foto del prodotto (anche legate a una variante) e prezzi fissati a mano nelle altre valute.
 * Senza un prezzo fisso la vetrina converte il prezzo in euro con il cambio del giorno.
 */
@Component({
  selector: 'app-product-extras',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h3>Foto</h3>
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    <p class="muted">
      Senza foto il negozio mostra un'immagine generica. Una foto legata a una variante compare
      quando il cliente sceglie quella variante.
    </p>
    <div class="photos">
      @for (image of images(); track image.id; let i = $index) {
        <figure class="photo">
          <img [src]="image.url" [alt]="image.alt ?? ''" />
          <select
            [attr.aria-label]="'Variante della foto ' + (i + 1)"
            [ngModel]="image.variantId"
            (ngModelChange)="link(image, $event)"
          >
            <option [ngValue]="null">Tutte le varianti</option>
            @for (v of product().variants; track v.id) {
              <option [ngValue]="v.id">{{ v.code }}</option>
            }
          </select>
          <div class="row">
            <button
              class="btn btn--small btn--ghost"
              type="button"
              [disabled]="i === 0"
              (click)="move(i, -1)"
            >
              ←
            </button>
            <button
              class="btn btn--small btn--ghost"
              type="button"
              [disabled]="i === images().length - 1"
              (click)="move(i, 1)"
            >
              →
            </button>
            <button class="btn btn--small btn--danger" type="button" (click)="remove(image)">
              Togli
            </button>
          </div>
        </figure>
      }
    </div>
    <label class="field">
      Aggiungi una foto (PNG, JPEG o WebP)
      <input
        type="file"
        accept="image/png,image/jpeg,image/webp"
        [disabled]="busy()"
        (change)="upload($event)"
      />
    </label>

    @if (rates().length) {
      <h3>Prezzi in altre valute</h3>
      <p class="muted">
        Lascia vuoto per usare il cambio del giorno sul prezzo in euro. Un prezzo scritto qui vale
        sempre.
      </p>
      <table class="table">
        <thead>
          <tr>
            <th>Variante</th>
            <th>EUR</th>
            @for (r of rates(); track r.currency) {
              <th>{{ r.currency }}</th>
            }
            <th></th>
          </tr>
        </thead>
        <tbody>
          @for (v of product().variants; track v.id) {
            <tr>
              <td>{{ v.code }}</td>
              <td>{{ v.price }}</td>
              @for (r of rates(); track r.currency) {
                <td>
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    [attr.aria-label]="'Prezzo ' + r.currency + ' ' + v.code"
                    [(ngModel)]="prices[v.id][r.currency]"
                  />
                </td>
              }
              <td>
                <button
                  class="btn btn--small btn--ghost"
                  type="button"
                  [disabled]="busy()"
                  (click)="savePrices(v.id)"
                >
                  Salva
                </button>
              </td>
            </tr>
          }
        </tbody>
      </table>
    }
  `,
  styles: `
    .photos {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
    }
    .photo {
      margin: 0;
      width: 9rem;
      display: grid;
      gap: 0.4rem;
    }
    .photo img {
      width: 100%;
      aspect-ratio: 1;
      object-fit: cover;
      border-radius: var(--radius);
    }
  `,
})
export class ProductExtras {
  private readonly api = inject(CatalogoVetrinaService);
  private readonly shopApi = inject(NegozioOnlineGestioneService);

  readonly product = input.required<ProductResponse>();

  protected readonly images = signal<ProductImageResponse[]>([]);
  protected readonly rates = signal<ExchangeRateResponse[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected prices: Record<string, Record<string, number | null>> = {};

  constructor() {
    this.shopApi.shopAdminExchangeRates().subscribe({
      next: (rates) => this.rates.set(rates),
      // Senza il permesso del negozio online si lavora solo sulle foto.
      error: () => undefined,
    });
    effect(() => {
      const product = this.product();
      this.api.productShopImages({ productId: product.id }).subscribe({
        next: (list) => this.images.set(list),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
      for (const variant of product.variants) {
        this.api.productShopPrices({ variantId: variant.id }).subscribe({
          next: (fixed) => {
            this.prices[variant.id] = { ...fixed };
          },
          error: () => undefined,
        });
        this.prices[variant.id] ??= {};
      }
    });
  }

  protected upload(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.api.productShopAddImage({ productId: this.product().id, body: { file } }).subscribe({
      next: (image) => {
        this.busy.set(false);
        input.value = '';
        this.images.update((list) => [...list, image]);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected link(image: ProductImageResponse, variantId: string | null): void {
    this.update(image, { variantId: variantId ?? undefined, position: image.position });
  }

  protected move(index: number, delta: number): void {
    const list = [...this.images()];
    const other = index + delta;
    [list[index], list[other]] = [list[other], list[index]];
    this.images.set(list.map((image, position) => ({ ...image, position })));
    list.forEach((image, position) =>
      this.update(image, { variantId: image.variantId ?? undefined, position }),
    );
  }

  protected remove(image: ProductImageResponse): void {
    this.api.productShopDeleteImage({ productId: image.productId, imageId: image.id }).subscribe({
      next: () => this.images.update((list) => list.filter((i) => i.id !== image.id)),
      error: (e: unknown) => this.fail(e),
    });
  }

  protected savePrices(variantId: string): void {
    const body: Record<string, number> = {};
    for (const [currency, price] of Object.entries(this.prices[variantId] ?? {})) {
      if (price !== null && price !== undefined && `${price}` !== '') {
        body[currency] = Number(price);
      }
    }
    this.busy.set(true);
    this.error.set(null);
    this.api.productShopReplacePrices({ variantId, body }).subscribe({
      next: () => this.busy.set(false),
      error: (e: unknown) => this.fail(e),
    });
  }

  private update(
    image: ProductImageResponse,
    body: { variantId?: string; position: number },
  ): void {
    this.api
      .productShopUpdateImage({
        productId: image.productId,
        imageId: image.id,
        body: { ...body, alt: image.alt ?? undefined },
      })
      .subscribe({
        next: (updated) =>
          this.images.update((list) => list.map((i) => (i.id === updated.id ? updated : i))),
        error: (e: unknown) => this.fail(e),
      });
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}
