import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { OrderResponse } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { Alert } from '@shared/ui/alert/alert';
import { ShopState } from './shop.state';

/** Annullo dell'ordine da parte del cliente, finche' il negozio lo permette e non e' spedito. */
@Component({
  selector: 'app-shop-order-cancel',
  imports: [Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>{{ shop.t('Hai cambiato idea?') }}</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (asking()) {
        <p>
          {{
            order().paidAt
              ? shop.t("Vuoi davvero annullare l'ordine? L'importo pagato ti viene rimborsato.")
              : shop.t("Vuoi davvero annullare l'ordine?")
          }}
        </p>
        <div class="row">
          <button class="btn btn--danger" type="button" [disabled]="busy()" (click)="cancel()">
            {{ shop.t("Sì, annulla l'ordine") }}
          </button>
          <button class="btn btn--ghost" type="button" (click)="asking.set(false)">
            {{ shop.t('No, tienilo') }}
          </button>
        </div>
      } @else {
        <p class="muted">
          {{ shop.t("Puoi annullare l'ordine fino al {0}, se non è già partito.", until()) }}
        </p>
        <div>
          <button class="btn" type="button" (click)="asking.set(true)">
            {{ shop.t('Annulla ordine') }}
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    .card {
      margin-bottom: 1rem;
    }
  `,
})
export class ShopOrderCancel {
  private readonly api = inject(NegozioOnlineService);
  protected readonly shop = inject(ShopState);

  readonly order = input.required<OrderResponse>();
  readonly cancelled = output<OrderResponse>();
  protected readonly asking = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly until = computed(() => this.shop.moment(this.order().cancellableUntil));

  protected cancel(): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.publicShopCancelOrder({ token: this.order().token }).subscribe({
      next: (order) => {
        this.busy.set(false);
        this.cancelled.emit(order);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.asking.set(false);
        this.error.set(this.shop.problem(e));
      },
    });
  }
}
