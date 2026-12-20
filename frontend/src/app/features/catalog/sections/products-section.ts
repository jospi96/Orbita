import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subscription } from 'rxjs';
import { ProductResponse, ProductSummaryResponse } from '@core/api/generated/models';
import { CatalogoProdottiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { PRODUCT_STATUS_LABELS, PRODUCT_TYPE_LABELS } from './labels';
import { ProductEditor } from './product-editor';

type StatusFilter = '' | ProductSummaryResponse['status'];

const PAGE_SIZE = 25;

/** Elenco prodotti con ricerca e filtri; un clic apre la scheda, "Nuovo prodotto" la apre vuota. */
@Component({
  selector: 'app-products-section',
  imports: [FormsModule, Alert, CurrencyPipe, ProductEditor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (editing(); as target) {
      <app-product-editor
        [productId]="target === 'new' ? null : target"
        (closed)="closeEditor()"
        (saved)="onSaved($event)"
      />
    } @else {
      <div class="card stack">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        <form class="row" (ngSubmit)="search(0)">
          <label class="field grow">
            Cerca per codice o titolo
            <input name="q" [(ngModel)]="query" />
          </label>
          <label class="field">
            Stato
            <select name="status" [(ngModel)]="status" (ngModelChange)="search(0)">
              <option value="">Tutti</option>
              <option value="DRAFT">Bozza</option>
              <option value="LOCAL">In vendita localmente</option>
              <option value="PUBLISHED">Pubblicato online</option>
            </select>
          </label>
          <button class="btn btn--ghost" type="submit">Cerca</button>
          <button class="btn btn--primary" type="button" (click)="editing.set('new')">
            Nuovo prodotto
          </button>
        </form>
        <table class="table">
          <thead>
            <tr>
              <th>Codice</th>
              <th>Titolo</th>
              <th>Marchio</th>
              <th>Tipo</th>
              <th>Varianti</th>
              <th>Prezzo</th>
              <th>Stato</th>
            </tr>
          </thead>
          <tbody>
            @for (p of items(); track p.id) {
              <tr class="clickable" (click)="editing.set(p.id)">
                <td>{{ p.code }}</td>
                <td>{{ p.title }}</td>
                <td>{{ p.brandName ?? '—' }}</td>
                <td>{{ typeLabels[p.type] }}</td>
                <td>{{ p.variantCount }}</td>
                <td>
                  @if (p.minPrice !== null && p.minPrice !== undefined) {
                    {{ p.minPrice | currency: 'EUR' }}
                    @if (p.maxPrice !== p.minPrice) {
                      – {{ p.maxPrice | currency: 'EUR' }}
                    }
                  } @else {
                    —
                  }
                </td>
                <td>
                  <span class="badge" [class.badge--success]="p.status === 'PUBLISHED'">
                    {{ statusLabels[p.status] }}
                  </span>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="7" class="muted">Nessun prodotto trovato.</td>
              </tr>
            }
          </tbody>
        </table>
        @if (total() > pageSize) {
          <div class="row">
            <button
              class="btn btn--ghost"
              type="button"
              [disabled]="page() === 0"
              (click)="search(page() - 1)"
            >
              Precedenti
            </button>
            <span class="muted">Pagina {{ page() + 1 }} di {{ pages() }}</span>
            <button
              class="btn btn--ghost"
              type="button"
              [disabled]="page() + 1 >= pages()"
              (click)="search(page() + 1)"
            >
              Successivi
            </button>
          </div>
        }
      </div>
    }
  `,
  styles: `
    .grow {
      flex: 1;
    }
    .clickable {
      cursor: pointer;
    }
  `,
})
export class ProductsSection {
  private readonly api = inject(CatalogoProdottiService);
  private pending?: Subscription;

  protected readonly typeLabels = PRODUCT_TYPE_LABELS;
  protected readonly statusLabels = PRODUCT_STATUS_LABELS;
  protected readonly pageSize = PAGE_SIZE;
  protected readonly items = signal<ProductSummaryResponse[]>([]);
  protected readonly total = signal(0);
  protected readonly page = signal(0);
  protected readonly editing = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected query = '';
  protected status: StatusFilter = '';

  constructor() {
    this.search(0);
  }

  protected pages(): number {
    return Math.max(1, Math.ceil(this.total() / PAGE_SIZE));
  }

  protected search(page: number): void {
    this.pending?.unsubscribe();
    this.error.set(null);
    this.pending = this.api
      .productSearch({
        q: this.query.trim() || undefined,
        status: this.status || undefined,
        page,
        size: PAGE_SIZE,
      })
      .subscribe({
        next: (result) => {
          this.items.set(result.items);
          this.total.set(result.total);
          this.page.set(result.page);
        },
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }

  protected closeEditor(): void {
    this.editing.set(null);
    this.search(this.page());
  }

  protected onSaved(product: ProductResponse): void {
    this.editing.set(product.id);
  }
}
