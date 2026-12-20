import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ShopCartLine } from '@core/api/generated/models';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ShopState } from './shop.state';

/** Carrello: quantita', rimozione e totale. Il pagamento arriva con la fase checkout. */
@Component({
  selector: 'app-shop-cart',
  imports: [RouterLink, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h1>Carrello</h1>
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (shop.cart(); as cart) {
      @if (cart.lines.length) {
        <table class="lines">
          <thead>
            <tr>
              <th>Prodotto</th>
              <th>Prezzo</th>
              <th>Quantità</th>
              <th>Totale</th>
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
                    <span class="thumb" aria-hidden="true">🛍️</span>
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
                      <div class="warn">Non più disponibile: toglilo dal carrello.</div>
                    }
                  </div>
                </td>
                <td>{{ shop.format(line.unitPrice) }}</td>
                <td class="qty">
                  <button
                    type="button"
                    [attr.aria-label]="'Meno ' + line.title"
                    [disabled]="busy()"
                    (click)="change(line, -1)"
                  >
                    −
                  </button>
                  <span>{{ line.quantity }}</span>
                  <button
                    type="button"
                    [attr.aria-label]="'Più ' + line.title"
                    [disabled]="busy()"
                    (click)="change(line, 1)"
                  >
                    +
                  </button>
                </td>
                <td>{{ shop.format(line.lineTotal) }}</td>
                <td>
                  <button
                    type="button"
                    class="btn btn--ghost"
                    [disabled]="busy()"
                    (click)="set(line, 0)"
                  >
                    Togli
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
        <div class="summary">
          <div class="total">Totale: {{ shop.format(cart.subtotal) }}</div>
          <p class="muted">IVA inclusa. Spedizione e sconti si calcolano al pagamento.</p>
          <button
            class="btn btn--primary"
            type="button"
            disabled
            title="Il pagamento sarà disponibile a breve"
          >
            Procedi al pagamento (a breve)
          </button>
        </div>
      } @else {
        <p>Il carrello è vuoto. <a [routerLink]="shop.base">Torna al negozio</a></p>
      }
    } @else {
      <p>Il carrello è vuoto. <a [routerLink]="shop.base">Torna al negozio</a></p>
    }
  `,
  styles: `
    .lines {
      width: 100%;
      border-collapse: collapse;
    }
    th,
    td {
      text-align: left;
      padding: 0.6rem 0.4rem;
      border-bottom: 1px solid color-mix(in srgb, var(--color-text) 12%, transparent);
    }
    .product {
      display: flex;
      gap: 0.8rem;
      align-items: center;
    }
    .product img,
    .thumb {
      width: 4rem;
      height: 4rem;
      object-fit: cover;
      border-radius: var(--radius);
      display: grid;
      place-items: center;
      background: color-mix(in srgb, var(--color-primary) 10%, var(--color-surface));
    }
    .qty span {
      display: inline-block;
      min-width: 2rem;
      text-align: center;
    }
    .summary {
      margin-top: 1.5rem;
      text-align: right;
    }
    .total {
      font-size: 1.4rem;
      font-weight: 700;
    }
    .muted {
      opacity: 0.7;
    }
    .warn {
      color: #b00020;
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
        this.error.set(problemMessage(e));
      },
    });
  }
}
