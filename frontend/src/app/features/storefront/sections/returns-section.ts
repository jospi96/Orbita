import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ShopReturnPageResponse,
  ShopReturnResponse,
  WarehouseResponse,
} from '@core/api/generated/models';
import {
  MagazzinoMagazziniService,
  NegozioOnlineEvasioneEResiService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime, formatMoney } from '@shared/util/format';
import { RETURN_STATUS_LABELS } from '@shared/util/return-status';
import { Observable } from 'rxjs';

type Status = ShopReturnResponse['status'];

/** Resi: il cliente li chiede, qui si approvano, si registra il rientro della merce e si rimborsa. */
@Component({
  selector: 'app-returns-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Resi</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <select
        name="status"
        aria-label="Stato del reso"
        [(ngModel)]="status"
        (ngModelChange)="load()"
      >
        <option value="">Tutti gli stati</option>
        @for (s of statuses; track s) {
          <option [value]="s">{{ label(s) }}</option>
        }
      </select>
      <table class="table">
        <thead>
          <tr>
            <th>Reso</th>
            <th>Ordine</th>
            <th>Richiesto il</th>
            <th>Motivo</th>
            <th>Stato</th>
          </tr>
        </thead>
        <tbody>
          @for (r of page()?.items ?? []; track r.id) {
            <tr class="clickable" (click)="open(r)">
              <td>
                <strong>{{ r.number }}</strong>
              </td>
              <td>{{ r.orderNumber }}</td>
              <td>{{ date(r.requestedAt) }}</td>
              <td>{{ r.reason }}</td>
              <td>{{ label(r.status) }}</td>
            </tr>
          } @empty {
            <tr>
              <td colspan="5">Nessun reso.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    @if (selected(); as r) {
      <div class="card stack">
        <div class="page-header">
          <h2>Reso {{ r.number }} · {{ label(r.status) }}</h2>
          <button class="btn btn--ghost btn--small" type="button" (click)="selected.set(null)">
            Chiudi
          </button>
        </div>
        <p>Ordine {{ r.orderNumber }} · {{ r.reason }}</p>
        @if (r.customerNote) {
          <p>Il cliente scrive: {{ r.customerNote }}</p>
        }
        @if (r.companyNote) {
          <p class="muted">Risposta data: {{ r.companyNote }}</p>
        }
        @for (l of r.lines; track l.orderLine) {
          <div class="row">
            <span>{{ l.quantity }} × {{ l.title }} {{ l.label ? '(' + l.label + ')' : '' }}</span>
            @if (r.status === 'APPROVED') {
              <label class="field"
                >Pezzi che tornano vendibili
                <input
                  type="number"
                  min="0"
                  [max]="l.quantity"
                  [name]="'restock-' + $index"
                  [(ngModel)]="restock[$index]"
              /></label>
            } @else if (r.status === 'RECEIVED' || r.status === 'REFUNDED') {
              <span class="muted">{{ l.restockQuantity }} tornati in magazzino</span>
            }
          </div>
        }

        @switch (r.status) {
          @case ('REQUESTED') {
            <label class="field"
              >Risposta al cliente (facoltativa)
              <textarea name="note" rows="2" maxlength="1000" [(ngModel)]="note"></textarea>
            </label>
            <div class="actions">
              <button
                class="btn btn--primary"
                type="button"
                [disabled]="busy()"
                (click)="decide(r, true)"
              >
                Approva
              </button>
              <button
                class="btn btn--ghost"
                type="button"
                [disabled]="busy()"
                (click)="decide(r, false)"
              >
                Rifiuta
              </button>
            </div>
          }
          @case ('APPROVED') {
            <label class="field"
              >Magazzino in cui rientra la merce
              <select name="warehouse" [(ngModel)]="warehouseId">
                <option value="">Quello da cui era partita</option>
                @for (w of warehouses(); track w.id) {
                  <option [value]="w.id">{{ w.name }}</option>
                }
              </select>
            </label>
            <div class="actions">
              <button
                class="btn btn--primary"
                type="button"
                [disabled]="busy()"
                (click)="receive(r)"
              >
                Merce rientrata
              </button>
            </div>
          }
          @case ('RECEIVED') {
            <form class="row" (ngSubmit)="refund(r)">
              <label class="field"
                >Rimborso (proposto {{ money(r.suggestedRefund, r.currency) }})
                <input
                  name="amount"
                  type="number"
                  min="0.01"
                  step="0.01"
                  required
                  [(ngModel)]="amount"
              /></label>
              <button class="btn btn--primary" type="submit" [disabled]="busy() || !amount">
                Rimborsa
              </button>
            </form>
          }
        }
      </div>
    }
  `,
  styles: `
    .clickable {
      cursor: pointer;
    }
    .card + .card {
      margin-top: 1rem;
    }
  `,
})
export class ReturnsSection implements OnInit {
  private readonly api = inject(NegozioOnlineEvasioneEResiService);
  private readonly warehouseApi = inject(MagazzinoMagazziniService);

  protected readonly page = signal<ShopReturnPageResponse | null>(null);
  protected readonly selected = signal<ShopReturnResponse | null>(null);
  protected readonly warehouses = signal<WarehouseResponse[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly statuses = Object.keys(RETURN_STATUS_LABELS) as Status[];
  protected readonly money = formatMoney;
  protected readonly date = formatDateTime;
  protected status: Status | '' = '';
  protected note = '';
  protected warehouseId = '';
  protected amount: number | null = null;
  protected restock: number[] = [];

  ngOnInit(): void {
    this.load();
    this.warehouseApi.warehouseList().subscribe({
      next: (list) => this.warehouses.set(list.filter((w) => w.active)),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected label(status: Status): string {
    return RETURN_STATUS_LABELS[status];
  }

  protected load(): void {
    this.api.shopFulfillmentReturns({ status: this.status || undefined, size: 100 }).subscribe({
      next: (page) => this.page.set(page),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected open(item: ShopReturnResponse): void {
    this.selected.set(item);
    this.note = '';
    this.warehouseId = '';
    this.amount = item.suggestedRefund;
    this.restock = item.lines.map((l) => l.quantity);
  }

  protected decide(item: ShopReturnResponse, approved: boolean): void {
    this.run(
      this.api.shopFulfillmentDecide({
        id: item.id,
        body: { approved, note: this.note || undefined },
      }),
    );
  }

  protected receive(item: ShopReturnResponse): void {
    const restock = Object.fromEntries(this.restock.map((q, i) => [String(i), Number(q) || 0]));
    this.run(
      this.api.shopFulfillmentReceive({
        id: item.id,
        body: { restock, warehouseId: this.warehouseId || undefined },
      }),
    );
  }

  protected refund(item: ShopReturnResponse): void {
    if (this.amount) {
      this.run(
        this.api.shopFulfillmentRefundReturn({ id: item.id, body: { amount: this.amount } }),
      );
    }
  }

  private run(request: Observable<ShopReturnResponse>): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.open(updated);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
