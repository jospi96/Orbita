import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { ShopReview } from '@core/api/generated/models';
import { NegozioOnlineRecensioniDeiClientiService } from '@core/api/generated/services';
import { Stars } from '@shared/ui/stars/stars';
import { ShopState } from './shop.state';

/** Recensioni pubblicate di un prodotto, tutte di chi lo ha comprato. */
@Component({
  selector: 'app-shop-reviews',
  imports: [Stars],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (reviews().length) {
      <section id="recensioni">
        <div class="head">
          <h2>{{ shop.t('Recensioni') }}</h2>
          @if (rating(); as r) {
            <app-stars [rating]="r" [outOf]="shop.t('stelle su 5')" />
            <span
              ><strong>{{ r.toLocaleString(shop.language() ?? 'it') }}</strong>
              {{
                shop.t(
                  'su 5 · {0} {1}',
                  total(),
                  total() === 1 ? shop.t('recensione') : shop.t('recensioni')
                )
              }}</span
            >
          }
        </div>
        <p class="muted">
          {{
            shop.t(
              'Può scrivere una recensione solo chi ha comprato il prodotto in questo negozio.'
            )
          }}
        </p>
        <div class="list">
          @for (r of reviews(); track $index) {
            <article>
              <div class="line">
                <app-stars [rating]="r.rating" [outOf]="shop.t('stelle su 5')" />
                @if (r.title) {
                  <strong>{{ r.title }}</strong>
                }
              </div>
              @if (r.body) {
                <p>{{ r.body }}</p>
              }
              <footer class="muted">{{ r.author }} · {{ date(r.publishedAt) }}</footer>
              @if (r.reply) {
                <div class="reply">
                  <strong>{{ shop.t('Risposta di {0}', shop.storefront()?.name) }}</strong>
                  <p>{{ r.reply }}</p>
                </div>
              }
            </article>
          }
        </div>
        @if (reviews().length < total()) {
          <button class="btn btn--ghost" type="button" [disabled]="busy()" (click)="more()">
            {{ shop.t('Mostra altre recensioni') }}
          </button>
        }
      </section>
    }
  `,
  styles: `
    section {
      margin-top: 3.5rem;
      padding-top: 2rem;
      border-top: 1px solid var(--color-border);
    }
    .head {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      gap: 0.5rem 1rem;
    }
    h2 {
      margin: 0;
      font-size: 1.375rem;
    }
    .list {
      display: grid;
      gap: 1.5rem;
      max-width: 46rem;
      margin: 1.5rem 0;
    }
    .line {
      display: flex;
      flex-wrap: wrap;
      gap: 0.25rem 0.75rem;
    }
    p {
      margin: 0.4rem 0;
      white-space: pre-line;
    }
    .reply {
      margin-top: 0.75rem;
      padding: 0.75rem 1rem;
      border-left: 3px solid var(--color-primary);
      background: color-mix(in srgb, var(--color-text) 3%, var(--color-surface));
    }
  `,
})
export class ShopReviews {
  protected readonly shop = inject(ShopState);
  private readonly api = inject(NegozioOnlineRecensioniDeiClientiService);

  readonly code = input.required<string>();
  readonly rating = input<number | null>();

  protected readonly reviews = signal<ShopReview[]>([]);
  protected readonly total = signal(0);
  protected readonly busy = signal(false);
  private page = 0;

  constructor() {
    effect(() => {
      const code = this.code();
      untracked(() => {
        this.reviews.set([]);
        this.page = 0;
        this.load(code);
      });
    });
  }

  protected more(): void {
    this.page++;
    this.load(this.code());
  }

  protected date(iso: string): string {
    return new Intl.DateTimeFormat(this.shop.language() ?? 'it', { dateStyle: 'long' }).format(
      new Date(iso),
    );
  }

  private load(code: string): void {
    this.busy.set(true);
    this.api.publicReviewOfProduct({ code, page: this.page }).subscribe({
      next: (result) => {
        this.busy.set(false);
        if (code === this.code()) {
          this.total.set(result.total);
          this.reviews.update((list) => [...list, ...result.items]);
        }
      },
      // Senza recensioni la scheda del prodotto si usa lo stesso.
      error: () => this.busy.set(false),
    });
  }
}
