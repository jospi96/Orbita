import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  OrderPageResponse,
  OrderSummaryResponse,
  PickingListResponse,
} from '@core/api/generated/models';
import {
  NegozioOnlineEvasioneEResiService,
  NegozioOnlineOrdiniESpedizioniService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime, formatMoney } from '@shared/util/format';
import { ORDER_STATUS_BADGES, ORDER_STATUS_LABELS } from '@shared/util/order-status';
import { OrderDetail } from './order-detail';
import { PickingList } from './picking-list';

type Status = OrderSummaryResponse['status'];

/** Ordini del negozio: elenco filtrabile, dettaglio con le azioni e lista di prelievo. */
@Component({
  selector: 'app-orders-section',
  imports: [FormsModule, Alert, OrderDetail, PickingList],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Ordini</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <form class="filters" (ngSubmit)="load(0)">
        <input name="q" placeholder="Numero, email o cognome" [(ngModel)]="q" />
        <select name="status" [(ngModel)]="status" (ngModelChange)="load(0)">
          <option value="">Tutti gli stati</option>
          @for (s of statuses; track s) {
            <option [value]="s">{{ label(s) }}</option>
          }
        </select>
        <button class="btn btn--ghost" type="submit">Cerca</button>
        <button class="btn btn--ghost" type="button" (click)="loadPicking()">
          Lista di prelievo
        </button>
      </form>
      <table class="table">
        <thead>
          <tr>
            <th>Numero</th>
            <th>Data</th>
            <th>Cliente</th>
            <th>Totale</th>
            <th>Pagamento</th>
            <th>Stato</th>
          </tr>
        </thead>
        <tbody>
          @for (o of page()?.items ?? []; track o.id) {
            <tr class="clickable" (click)="selected.set(o.id)">
              <td>
                <strong>{{ o.number }}</strong>
                @if (o.invoiceRequested) {
                  <span class="badge">Fattura</span>
                }
                @if (o.channel === 'QUOTE') {
                  <span class="badge">Preventivo</span>
                }
              </td>
              <td>{{ date(o.placedAt) }}</td>
              <td>
                {{ o.customerName }}<br /><span class="muted">{{ o.email }}</span>
              </td>
              <td>{{ money(o.total, o.currency) }}</td>
              <td>{{ o.paymentMethod }}</td>
              <td>
                <span [class]="badges[o.status]">{{ o.statusName ?? label(o.status) }}</span>
                @if (!o.paid && o.status !== 'PENDING_PAYMENT' && o.status !== 'CANCELLED') {
                  <span class="badge badge--warning">Da incassare</span>
                }
              </td>
            </tr>
          } @empty {
            <tr>
              <td colspan="6">Nessun ordine.</td>
            </tr>
          }
        </tbody>
      </table>
      @if (page(); as p) {
        @if (p.total > p.size) {
          <div class="pager">
            <button
              class="btn btn--small"
              type="button"
              [disabled]="p.page === 0"
              (click)="load(p.page - 1)"
            >
              Precedenti
            </button>
            <span>Pagina {{ p.page + 1 }}</span>
            <button
              class="btn btn--small"
              type="button"
              [disabled]="(p.page + 1) * p.size >= p.total"
              (click)="load(p.page + 1)"
            >
              Successivi
            </button>
          </div>
        }
      }
    </div>

    @if (picking(); as list) {
      <app-picking-list class="detail" [list]="list" (closed)="picking.set(null)" />
    }
    @if (selected(); as id) {
      <app-order-detail
        class="detail"
        [orderId]="id"
        (changed)="load(page()?.page ?? 0)"
        (closed)="selected.set(null)"
      />
    }
  `,
  styles: `
    .filters {
      display: flex;
      gap: 0.6rem;
      flex-wrap: wrap;
    }
    .filters > input {
      flex: 1 1 16rem;
      width: auto;
    }
    .filters > select {
      width: auto;
    }
    .clickable {
      cursor: pointer;
    }
    .pager {
      display: flex;
      gap: 1rem;
      align-items: center;
      justify-content: center;
    }
    .detail {
      display: block;
      margin-top: 1rem;
    }
  `,
})
export class OrdersSection implements OnInit {
  private readonly api = inject(NegozioOnlineOrdiniESpedizioniService);
  private readonly fulfillment = inject(NegozioOnlineEvasioneEResiService);

  protected readonly page = signal<OrderPageResponse | null>(null);
  protected readonly selected = signal<string | null>(null);
  protected readonly picking = signal<PickingListResponse | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly badges = ORDER_STATUS_BADGES;
  protected readonly statuses = Object.keys(ORDER_STATUS_LABELS) as Status[];
  protected readonly money = formatMoney;
  protected readonly date = formatDateTime;
  protected q = '';
  protected status: Status | '' = '';

  ngOnInit(): void {
    this.load(0);
  }

  protected label(status: Status): string {
    return ORDER_STATUS_LABELS[status];
  }

  protected load(page: number): void {
    this.api
      .shopOrderAdminOrders({
        q: this.q || undefined,
        status: this.status || undefined,
        page,
        size: 20,
      })
      .subscribe({
        next: (result) => this.page.set(result),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }

  /** Merce da prelevare per tutti gli ordini pagati o in preparazione. */
  protected loadPicking(): void {
    this.fulfillment.shopFulfillmentPickingList().subscribe({
      next: (list) => this.picking.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
