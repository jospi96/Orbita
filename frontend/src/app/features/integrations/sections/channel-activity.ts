import { ChangeDetectionStrategy, Component, inject, input, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ListingPageResponse, ListingResponse, SalePageResponse } from '@core/api/generated/models';
import { MarketplaceService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime, formatMoney } from '@shared/util/format';
import { LISTING_STATUS_LABELS, SALE_STATUS_LABELS } from './integration-labels';

/** Articoli di un canale, con il motivo di quelli rifiutati, e vendite arrivate da lì. */
@Component({
  selector: 'app-channel-activity',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    <div class="page-header">
      <h3>Articoli</h3>
      <label class="field"
        >Mostra
        <select name="status" [(ngModel)]="status" (ngModelChange)="loadListings(0)">
          <option value="">Tutti</option>
          @for (s of statuses; track s[0]) {
            <option [value]="s[0]">{{ s[1] }}</option>
          }
        </select>
      </label>
    </div>
    @if (listings(); as page) {
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Articolo</th>
            <th scope="col">Stato</th>
            <th scope="col">Pezzi</th>
            <th scope="col">Prezzo</th>
          </tr>
        </thead>
        <tbody>
          @for (l of page.items; track l.variantId) {
            <tr>
              <td>
                {{ l.title }}
                <div class="muted">{{ l.sku }}</div>
              </td>
              <td>
                <span class="badge" [class.badge--danger]="l.status === 'ERROR'">{{
                  listingLabels[l.status]
                }}</span>
                @if (l.error) {
                  <div class="muted">{{ l.error }}</div>
                }
              </td>
              <td>{{ l.quantity ?? '–' }}</td>
              <td>{{ l.price === null ? '–' : money(l.price, 'EUR') }}</td>
            </tr>
          } @empty {
            <tr>
              <td colspan="4" class="muted">Nessun articolo.</td>
            </tr>
          }
        </tbody>
      </table>
      @if (page.total > page.size) {
        <div class="actions">
          <button
            class="btn btn--ghost btn--small"
            type="button"
            [disabled]="page.page === 0"
            (click)="loadListings(page.page - 1)"
          >
            Indietro
          </button>
          <button
            class="btn btn--ghost btn--small"
            type="button"
            [disabled]="(page.page + 1) * page.size >= page.total"
            (click)="loadListings(page.page + 1)"
          >
            Avanti
          </button>
        </div>
      }
    }
    <h3>Ultime vendite</h3>
    <p class="muted">Spedizioni e rimborsi si gestiscono sul canale: qui si scarica la merce.</p>
    <table class="table">
      <thead>
        <tr>
          <th scope="col">Ordine</th>
          <th scope="col">Articolo</th>
          <th scope="col">Pezzi</th>
          <th scope="col">Magazzino</th>
        </tr>
      </thead>
      <tbody>
        @for (s of sales()?.items; track $index) {
          <tr>
            <td>
              {{ s.orderId }}
              <div class="muted">{{ dateTime(s.orderedAt) }}</div>
            </td>
            <td>{{ s.title ?? s.sku }}</td>
            <td>{{ s.quantity }}</td>
            <td>
              <span class="badge" [class.badge--danger]="s.status === 'PROBLEM'">{{
                saleLabels[s.status]
              }}</span>
              @if (s.problem) {
                <div class="muted">{{ s.problem }}</div>
              }
            </td>
          </tr>
        } @empty {
          <tr>
            <td colspan="4" class="muted">Nessuna vendita.</td>
          </tr>
        }
      </tbody>
    </table>
  `,
  styles: `
    :host {
      display: grid;
      gap: 0.75rem;
    }
    h3,
    p {
      margin: 0;
    }
  `,
})
export class ChannelActivity implements OnInit {
  private readonly api = inject(MarketplaceService);

  readonly code = input.required<string>();

  protected readonly listingLabels = LISTING_STATUS_LABELS;
  protected readonly saleLabels = SALE_STATUS_LABELS;
  protected readonly statuses = Object.entries(LISTING_STATUS_LABELS);
  protected readonly dateTime = formatDateTime;
  protected readonly money = formatMoney;
  protected readonly listings = signal<ListingPageResponse | null>(null);
  protected readonly sales = signal<SalePageResponse | null>(null);
  protected readonly error = signal<string | null>(null);
  protected status: ListingResponse['status'] | '' = '';

  ngOnInit(): void {
    this.loadListings(0);
    this.api.marketplaceSales({ code: this.code() }).subscribe({
      next: (page) => this.sales.set(page),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected loadListings(page: number): void {
    this.api
      .marketplaceListings({ code: this.code(), page, status: this.status || undefined })
      .subscribe({
        next: (result) => this.listings.set(result),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }
}
