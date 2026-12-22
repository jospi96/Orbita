import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { OrderReviewsResponse } from '@core/api/generated/models';
import { NegozioOnlineRecensioniDeiClientiService } from '@core/api/generated/services';
import { Alert } from '@shared/ui/alert/alert';
import { Stars } from '@shared/ui/stars/stars';

const RATINGS: readonly { value: number; label: ShopText }[] = [
  { value: 5, label: '5 stelle: ottimo' },
  { value: 4, label: '4 stelle: buono' },
  { value: 3, label: '3 stelle: nella media' },
  { value: 2, label: '2 stelle: scarso' },
  { value: 1, label: '1 stella: pessimo' },
];
import { ShopText } from './shop-texts';
import { ShopState } from './shop.state';

/** Recensioni dei prodotti di un ordine, dalla pagina che il cliente apre con il suo link. */
@Component({
  selector: 'app-shop-order-reviews',
  imports: [FormsModule, Alert, Stars],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (options(); as o) {
      @if (o.open && o.items.length) {
        <div class="card stack">
          <h2>{{ shop.t('Come ti sei trovato?') }}</h2>
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          @for (item of o.items; track item.productCode) {
            <div class="item">
              @if (item.imageUrl) {
                <img [src]="item.imageUrl" alt="" />
              }
              <div class="about">
                <strong>{{ item.title }}</strong>
                @if (item.rating) {
                  <div>
                    <app-stars [rating]="item.rating" [outOf]="shop.t('stelle su 5')" />
                    <span class="muted">
                      {{
                        item.status === 'PENDING'
                          ? shop.t('Grazie! La recensione sarà visibile dopo un controllo.')
                          : item.status === 'PUBLISHED'
                            ? shop.t('Grazie per la tua recensione.')
                            : shop.t('La recensione non è stata pubblicata.')
                      }}
                    </span>
                  </div>
                } @else if (writing() !== item.productCode) {
                  <div>
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="write(item.productCode, o.author)"
                    >
                      {{ shop.t('Scrivi una recensione') }}
                    </button>
                  </div>
                } @else {
                  <form class="stack" (ngSubmit)="send(item.productCode)" #f="ngForm">
                    <label class="field"
                      >{{ shop.t('Voto') }}
                      <select name="rating" [(ngModel)]="rating">
                        @for (r of ratings; track r.value) {
                          <option [ngValue]="r.value">{{ shop.t(r.label) }}</option>
                        }
                      </select>
                    </label>
                    <label class="field"
                      >{{ shop.t('Titolo (facoltativo)') }}
                      <input name="title" maxlength="150" [(ngModel)]="title" />
                    </label>
                    <label class="field"
                      >{{ shop.t('La tua opinione (facoltativa)') }}
                      <textarea name="body" rows="4" maxlength="2000" [(ngModel)]="body"></textarea>
                    </label>
                    <label class="field"
                      >{{ shop.t('Nome che si vedrà') }}
                      <input name="author" required maxlength="100" [(ngModel)]="author" />
                    </label>
                    <div class="actions">
                      <button
                        class="btn btn--primary"
                        type="submit"
                        [disabled]="busy() || !f.valid"
                      >
                        {{ shop.t('Pubblica') }}
                      </button>
                      <button class="btn btn--ghost" type="button" (click)="writing.set(null)">
                        {{ shop.t('Annulla') }}
                      </button>
                    </div>
                  </form>
                }
              </div>
            </div>
          }
        </div>
      }
    }
  `,
  styles: `
    .card {
      margin-bottom: 1rem;
    }
    .item {
      display: flex;
      gap: 1rem;
      align-items: flex-start;
    }
    .item img {
      width: 4rem;
      aspect-ratio: 1;
      object-fit: cover;
      border-radius: var(--radius);
    }
    .about {
      flex: 1;
      display: grid;
      gap: 0.4rem;
    }
  `,
})
export class ShopOrderReviews {
  protected readonly shop = inject(ShopState);
  private readonly api = inject(NegozioOnlineRecensioniDeiClientiService);

  readonly token = input.required<string>();

  protected readonly ratings = RATINGS;
  protected readonly options = signal<OrderReviewsResponse | null>(null);
  protected readonly writing = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected rating = 5;
  protected title = '';
  protected body = '';
  protected author = '';

  constructor() {
    effect(() => {
      const token = this.token();
      untracked(() =>
        // Se non risponde la pagina dell'ordine resta com'era.
        this.api.publicReviewOfOrder({ token }).subscribe({
          next: (options) => this.options.set(options),
          error: () => this.options.set(null),
        }),
      );
    });
  }

  protected write(productCode: string, author: string): void {
    this.rating = 5;
    this.title = '';
    this.body = '';
    this.author = author;
    this.error.set(null);
    this.writing.set(productCode);
  }

  protected send(productCode: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.api
      .publicReviewSubmit({
        token: this.token(),
        body: {
          productCode,
          rating: this.rating,
          title: this.title || undefined,
          body: this.body || undefined,
          author: this.author,
        },
      })
      .subscribe({
        next: (options) => {
          this.busy.set(false);
          this.writing.set(null);
          this.options.set(options);
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(this.shop.problem(e));
        },
      });
  }
}
