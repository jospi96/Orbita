import { ChangeDetectionStrategy, Component, inject, OnInit, output, signal } from '@angular/core';
import { CartReminderPageResponse, MarketingSettingsDto } from '@core/api/generated/models';
import { MarketingService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime, formatMoney } from '@shared/util/format';

const SIZE = 20;

/** Promemoria mandati per i carrelli lasciati a meta' e ordini che ne sono nati. */
@Component({
  selector: 'app-cart-reminders-section',
  imports: [Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (settings() && !settings()!.cartRecoveryEnabled) {
      <app-alert tone="info">
        I promemoria sono spenti: nessun cliente riceve email per il carrello.
        <button class="btn btn--small" type="button" (click)="configure.emit()">Attivali</button>
      </app-alert>
    }
    @if (page(); as p) {
      <div class="figures">
        <div class="card">
          <span class="muted">Promemoria negli ultimi 30 giorni</span>
          <strong>{{ p.lastMonth.reminders }}</strong>
          <span class="muted">{{
            p.lastMonth.carts === 1 ? 'per un carrello' : 'per ' + p.lastMonth.carts + ' carrelli'
          }}</span>
        </div>
        <div class="card">
          <span class="muted">Ordini recuperati</span>
          <strong>{{ p.lastMonth.orders }}</strong>
          <span class="muted">{{ rate(p) }} dei carrelli</span>
        </div>
        <div class="card">
          <span class="muted">Valore recuperato</span>
          <strong>{{ money(p.lastMonth.revenue, 'EUR') }}</strong>
          <span class="muted">totale degli ordini</span>
        </div>
      </div>
      <div class="card stack">
        <h2>Promemoria mandati</h2>
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Quando</th>
              <th scope="col">Cliente</th>
              <th scope="col">Promemoria</th>
              <th scope="col">Carrello</th>
              <th scope="col">Ordine</th>
            </tr>
          </thead>
          <tbody>
            @for (r of p.items; track r.id) {
              <tr>
                <td>{{ dateTime(r.sentAt) }}</td>
                <td>{{ r.email }}</td>
                <td>{{ r.step === 1 ? 'Primo' : 'Secondo' }}</td>
                <td>{{ money(r.cartTotal, r.currency) }}</td>
                <td>
                  @if (r.orderNumber) {
                    <span class="badge">{{ r.orderNumber }}</span>
                    {{ money(r.orderTotal ?? 0, 'EUR') }}
                  } @else {
                    <span class="muted">Non ancora</span>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">Nessun promemoria mandato.</td>
              </tr>
            }
          </tbody>
        </table>
        @if (p.total > size) {
          <div class="actions">
            <button
              class="btn btn--ghost btn--small"
              type="button"
              [disabled]="p.page === 0"
              (click)="load(p.page - 1)"
            >
              Più recenti
            </button>
            <button
              class="btn btn--ghost btn--small"
              type="button"
              [disabled]="(p.page + 1) * size >= p.total"
              (click)="load(p.page + 1)"
            >
              Più vecchi
            </button>
          </div>
        }
      </div>
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: 1rem;
    }
    .figures {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr));
      gap: 1rem;
    }
    .figures .card {
      display: grid;
      gap: 0.25rem;
      margin: 0;
    }
    .figures strong {
      font-size: 1.75rem;
      font-variant-numeric: tabular-nums;
    }
  `,
})
export class CartRemindersSection implements OnInit {
  private readonly api = inject(MarketingService);

  readonly configure = output();

  protected readonly size = SIZE;
  protected readonly money = formatMoney;
  protected readonly dateTime = formatDateTime;
  protected readonly page = signal<CartReminderPageResponse | null>(null);
  protected readonly settings = signal<MarketingSettingsDto | null>(null);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.load(0);
    this.api.marketingSettings().subscribe((settings) => this.settings.set(settings));
  }

  protected load(page: number): void {
    this.api.marketingCartReminders({ page, size: SIZE }).subscribe({
      next: (result) => this.page.set(result),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected rate(page: CartReminderPageResponse): string {
    const { orders, carts } = page.lastMonth;
    return `${carts ? Math.round((orders / carts) * 100) : 0}%`;
  }
}
