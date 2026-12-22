import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ShopCartLine } from '@core/api/generated/models';
import { Alert } from '@shared/ui/alert/alert';
import { Icon } from '@shared/ui/icon/icon';
import { ShopState } from './shop.state';

/** Carrello: quantita', rimozione e totale, poi il checkout. */
@Component({
  selector: 'app-shop-cart',
  imports: [RouterLink, Alert, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h1>{{ shop.t('Carrello') }}</h1>
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (shop.cart(); as cart) {
      @if (cart.lines.length) {
        <div class="layout">
          <table class="lines table">
            <thead>
              <tr>
                <th>{{ shop.t('Prodotto') }}</th>
                <th class="unit">{{ shop.t('Prezzo') }}</th>
                <th>{{ shop.t('Quantità') }}</th>
                <th>{{ shop.t('Totale') }}</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              @for (line of cart.lines; track line.variantId) {
                <tr>
                  <td class="product">
                    @if (line.imageUrl) {
                      <img [src]="line.imageUrl" alt="" />
                    } @else {
                      <span class="thumb"><app-icon name="image" /></span>
                    }
                    <div>
                      <a [routerLink]="[shop.base, 'p', line.productCode, line.slug]">{{
                        line.title
                      }}</a>
                      <div class="muted">
                        @for (o of line.options; track o.valueId; let last = $last) {
                          {{ o.attribute }}: {{ o.value }}
                          @if (!last) {
                            ·
                          }
                        }
                      </div>
                      @if (line.availability === 'OUT_OF_STOCK') {
                        <div class="warn">
                          {{ shop.t('Non più disponibile: toglilo dal carrello.') }}
                        </div>
                      }
                    </div>
                  </td>
                  <td class="unit">{{ shop.format(line.unitPrice) }}</td>
                  <td>
                    <div class="qty">
                      <button
                        type="button"
                        [attr.aria-label]="shop.t('Meno {0}', line.title)"
                        [disabled]="busy()"
                        (click)="change(line, -1)"
                      >
                        −
                      </button>
                      <span>{{ line.quantity }}</span>
                      <button
                        type="button"
                        [attr.aria-label]="shop.t('Più {0}', line.title)"
                        [disabled]="busy()"
                        (click)="change(line, 1)"
                      >
                        +
                      </button>
                    </div>
                  </td>
                  <td>{{ shop.format(line.lineTotal) }}</td>
                  <td>
                    <button
                      type="button"
                      class="btn btn--ghost"
                      [disabled]="busy()"
                      (click)="set(line, 0)"
                    >
                      {{ shop.t('Togli') }}
                    </button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
          <div class="summary card">
            <div class="total">
              <span>{{ shop.t('Totale') }}</span> <span>{{ shop.format(cart.subtotal) }}</span>
            </div>
            <p class="muted">{{ shop.t('IVA inclusa. La spedizione si calcola al pagamento.') }}</p>
            <a class="btn btn--primary" [routerLink]="[shop.base, 'checkout']">{{
              shop.t('Procedi al pagamento')
            }}</a>
          </div>
        </div>
      } @else {
        <p>
          {{ shop.t('Il carrello è vuoto.') }}
          <a [routerLink]="shop.base">{{ shop.t('Torna al negozio') }}</a>
        </p>
      }
    } @else {
      <p>
        {{ shop.t('Il carrello è vuoto.') }}
        <a [routerLink]="shop.base">{{ shop.t('Torna al negozio') }}</a>
      </p>
    }
  `,
  styles: `
    .layout {
      display: grid;
      grid-template-columns: minmax(0, 1fr) 20rem;
      gap: 2.5rem;
      align-items: start;
    }
    .lines thead th {
      background: none;
    }
    .lines th:first-child,
    .lines td:first-child {
      padding-left: 0;
    }
    .lines td {
      padding-block: 1rem;
    }
    .product {
      display: flex;
      gap: 1rem;
      align-items: center;
    }
    .product a {
      color: inherit;
      font-weight: 500;
      text-decoration: none;
    }
    .product a:hover {
      color: var(--color-primary);
      text-decoration: underline;
    }
    .product img,
    .thumb {
      flex: none;
      width: 4.5rem;
      height: 4.5rem;
      object-fit: cover;
      border-radius: var(--radius);
      display: grid;
      place-items: center;
      background: color-mix(in srgb, var(--color-text) 4%, var(--color-surface));
      color: color-mix(in srgb, var(--color-text) 28%, transparent);
    }
    .qty {
      display: inline-flex;
      align-items: center;
      border: 1px solid var(--color-border-strong);
      border-radius: var(--radius);
    }
    .qty span {
      min-width: 1.75rem;
      text-align: center;
    }
    .qty button {
      width: 2.25rem;
      height: 2.25rem;
      border: 0;
      border-radius: var(--radius);
      background: none;
      color: inherit;
      font: inherit;
      font-size: 1.1rem;
      cursor: pointer;
    }
    .qty button:hover:not(:disabled) {
      background: var(--color-hover);
    }
    .summary {
      display: grid;
      gap: 0.75rem;
    }
    .summary p {
      margin: 0;
      font-size: 0.875rem;
    }
    .summary .btn {
      min-height: 3rem;
    }
    .total {
      display: flex;
      justify-content: space-between;
      font-size: 1.2rem;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }
    .warn {
      color: var(--color-danger);
    }
    @media (max-width: 900px) {
      .layout {
        grid-template-columns: minmax(0, 1fr);
        gap: 1.5rem;
      }
    }
    @media (max-width: 640px) {
      .lines,
      .lines tbody {
        display: block;
      }
      .lines thead,
      .unit {
        display: none;
      }
      .lines tr {
        display: flex;
        flex-wrap: wrap;
        gap: 0.75rem;
        align-items: center;
        justify-content: space-between;
        padding-block: 1rem;
        border-bottom: 1px solid var(--color-border);
      }
      .lines td {
        padding: 0;
        border: 0;
      }
      .lines .product {
        flex-basis: 100%;
      }
    }
  `,
})
export class ShopCartPage {
  protected readonly shop = inject(ShopState);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected change(line: ShopCartLine, delta: number): void {
    this.set(line, line.quantity + delta);
  }

  protected set(line: ShopCartLine, quantity: number): void {
    this.busy.set(true);
    this.error.set(null);
    this.shop.setLine(line.variantId, Math.max(0, quantity)).subscribe({
      next: () => this.busy.set(false),
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(this.shop.problem(e));
      },
    });
  }
}
