import {
  ChangeDetectionStrategy,
  Component,
  inject,
  input,
  OnInit,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ChannelResponse,
  PublicCategory,
  ShopProduct,
  StorefrontResponse,
} from '@core/api/generated/models';
import { MarketplaceService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Quali prodotti pubblicare su un canale, con quanti pezzi di margine e in quali categorie. */
@Component({
  selector: 'app-channel-setup',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="stack" (ngSubmit)="save()" #f="ngForm">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="row">
        @if (storefronts().length > 1) {
          <label class="field"
            >Insegna
            <select name="storefront" [(ngModel)]="storefrontId" (ngModelChange)="loadCategories()">
              @for (s of storefronts(); track s.id) {
                <option [value]="s.id">{{ s.name }}</option>
              }
            </select>
          </label>
        }
        <label class="field"
          >Pezzi da tenere da parte
          <input
            name="buffer"
            type="number"
            required
            min="0"
            max="1000"
            [(ngModel)]="stockBuffer"
          />
        </label>
      </div>
      <p class="muted">
        Tenerne da parte qualcuno evita di vendere lo stesso pezzo nel negozio e sul canale.
      </p>
      <fieldset class="stack">
        <legend>Prodotti</legend>
        <label class="check"
          ><input type="radio" name="all" [value]="true" [(ngModel)]="allProducts" /> Tutti i
          prodotti in vendita nel negozio</label
        >
        <label class="check"
          ><input type="radio" name="all" [value]="false" [(ngModel)]="allProducts" /> Solo quelli
          che scelgo</label
        >
        @if (!allProducts) {
          <label class="field"
            >Cerca un prodotto
            <input
              name="search"
              type="search"
              autocomplete="off"
              [ngModel]="search()"
              (ngModelChange)="find($event)"
            />
          </label>
          @if (found().length) {
            <div class="actions">
              @for (p of found(); track p.id) {
                <button class="btn btn--ghost btn--small" type="button" (click)="add(p)">
                  Aggiungi {{ p.title }}
                </button>
              }
            </div>
          }
          @for (p of products(); track p.id) {
            <div class="picked">
              <span>{{ p.title }}</span>
              <button
                class="btn btn--ghost btn--small"
                type="button"
                [attr.aria-label]="'Togli ' + p.title"
                (click)="drop(p.id)"
              >
                Togli
              </button>
            </div>
          } @empty {
            <p class="muted">Nessun prodotto: salvando così gli annunci si chiudono.</p>
          }
        }
      </fieldset>
      @if (categories().length) {
        <details>
          <summary>Categorie su {{ channel().name }} (facoltative)</summary>
          <p class="muted">Scrivi il numero della categoria del canale accanto alle tue.</p>
          @for (c of categories(); track c.id) {
            <label class="category"
              ><span>{{ c.name }}</span>
              <input [name]="c.id" maxlength="200" [(ngModel)]="mapped[c.id]" />
            </label>
          }
        </details>
      }
      <div class="actions">
        <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
          Salva
        </button>
        <button class="btn btn--ghost" type="button" (click)="cancelled.emit()">Annulla</button>
      </div>
    </form>
  `,
  styles: `
    p {
      margin: 0;
    }
    fieldset {
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
      padding: 1rem;
    }
    .picked,
    .category {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1rem;
    }
    .category {
      padding-block: 0.35rem;
      max-width: 34rem;
    }
    summary {
      cursor: pointer;
    }
  `,
})
export class ChannelSetup implements OnInit {
  private readonly api = inject(MarketplaceService);

  readonly channel = input.required<ChannelResponse>();
  readonly storefronts = input.required<StorefrontResponse[]>();
  readonly saved = output();
  readonly cancelled = output();

  protected readonly products = signal<{ id: string; title: string }[]>([]);
  protected readonly found = signal<ShopProduct[]>([]);
  protected readonly search = signal('');
  protected readonly categories = signal<PublicCategory[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected storefrontId = '';
  protected allProducts = true;
  protected stockBuffer = 0;
  protected mapped: Record<string, string> = {};

  ngOnInit(): void {
    const setup = this.channel().setup;
    this.storefrontId = setup?.storefrontId ?? this.storefronts()[0].id;
    this.allProducts = setup?.allProducts ?? true;
    this.stockBuffer = setup?.stockBuffer ?? 0;
    this.mapped = { ...setup?.categories };
    this.loadCategories();
    if (setup?.productIds.length) {
      this.products.set(setup.productIds.map((id) => ({ id, title: 'Prodotto non in vendita' })));
      this.api
        .marketplaceProducts({ storefrontId: setup.storefrontId, ids: setup.productIds })
        .subscribe({
          next: (list) => {
            const titles = new Map(list.map((p) => [p.id, p.title]));
            this.products.update((all) =>
              all.map((p) => ({ ...p, title: titles.get(p.id) ?? p.title })),
            );
          },
          error: (e: unknown) => this.error.set(problemMessage(e)),
        });
    }
  }

  protected loadCategories(): void {
    this.api.marketplaceCategories({ storefrontId: this.storefrontId }).subscribe({
      next: (categories) => this.categories.set(categories),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected find(text: string): void {
    this.search.set(text);
    if (text.trim().length < 2) {
      this.found.set([]);
      return;
    }
    this.api
      .marketplaceProducts({ storefrontId: this.storefrontId, q: text.trim() })
      .subscribe((list) => {
        // Una risposta lenta non copre una ricerca più recente.
        if (this.search() === text) {
          const chosen = new Set(this.products().map((p) => p.id));
          this.found.set(list.filter((p) => !chosen.has(p.id)));
        }
      });
  }

  protected add(product: ShopProduct): void {
    this.products.update((list) => [...list, { id: product.id, title: product.title }]);
    this.found.update((list) => list.filter((p) => p.id !== product.id));
  }

  protected drop(id: string): void {
    this.products.update((list) => list.filter((p) => p.id !== id));
  }

  protected save(): void {
    this.busy.set(true);
    this.error.set(null);
    const categories = Object.fromEntries(
      Object.entries(this.mapped)
        .map(([id, value]) => [id, value?.trim()])
        .filter(([, value]) => value),
    );
    this.api
      .marketplaceUpdateChannel({
        code: this.channel().code,
        body: {
          storefrontId: this.storefrontId,
          allProducts: this.allProducts,
          productIds: this.products().map((p) => p.id),
          stockBuffer: this.stockBuffer,
          categories,
        },
      })
      .subscribe({
        next: () => this.saved.emit(),
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }
}
