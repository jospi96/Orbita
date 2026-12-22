import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MovementResponse, WarehouseResponse } from '@core/api/generated/models';
import { MagazzinoGiacenzeService, MagazzinoMagazziniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatMoney } from '@shared/util/format';
import { MOVEMENT_TYPE_LABELS } from './labels';

const PAGE_SIZE = 50;

/** Storico dei movimenti, dal piu' recente, filtrabile per magazzino. */
@Component({
  selector: 'app-movements-section',
  imports: [FormsModule, Alert, DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Movimenti</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <label class="field">
        Magazzino
        <select name="warehouse" [(ngModel)]="warehouseId" (ngModelChange)="load(0)">
          <option value="">Tutti</option>
          @for (w of warehouses(); track w.id) {
            <option [value]="w.id">{{ w.name }}</option>
          }
        </select>
      </label>
      <div class="scroll">
        <table class="table">
          <thead>
            <tr>
              <th>Data</th>
              <th>Tipo</th>
              <th>Variante</th>
              <th>Magazzino</th>
              <th class="num">Quantità</th>
              <th class="num">Costo</th>
              <th>Riferimento</th>
              <th>Nota</th>
              <th>Utente</th>
            </tr>
          </thead>
          <tbody>
            @for (m of movements(); track m.id) {
              <tr>
                <td>{{ m.createdAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                <td>{{ labels[m.type] }}</td>
                <td>
                  <strong>{{ m.variantCode }}</strong>
                  <div class="muted">{{ m.title }}</div>
                </td>
                <td>{{ m.warehouseName }}</td>
                <td class="num" [class.out]="m.quantity < 0">
                  {{ m.quantity > 0 ? '+' : '' }}{{ m.quantity }}
                </td>
                <td class="num">
                  {{ m.unitCost === null ? '' : money(m.unitCost, 'EUR', 4) }}
                </td>
                <td>{{ m.reference ?? '' }}</td>
                <td>{{ m.note ?? '' }}</td>
                <td class="muted">{{ m.createdBy ?? '' }}</td>
              </tr>
            } @empty {
              <tr>
                <td colspan="9" class="muted">Nessun movimento.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <div class="row">
        <button
          class="btn btn--ghost"
          type="button"
          [disabled]="page() === 0"
          (click)="load(page() - 1)"
        >
          Precedenti
        </button>
        <span class="muted">{{ total() }} movimenti</span>
        <button
          class="btn btn--ghost"
          type="button"
          [disabled]="(page() + 1) * pageSize >= total()"
          (click)="load(page() + 1)"
        >
          Successivi
        </button>
      </div>
    </div>
  `,
  styles: `
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
    .out {
      color: var(--color-danger, #b91c1c);
    }
  `,
})
export class MovementsSection {
  protected readonly money = formatMoney;
  private readonly api = inject(MagazzinoGiacenzeService);

  protected readonly labels = MOVEMENT_TYPE_LABELS;
  protected readonly pageSize = PAGE_SIZE;
  protected readonly movements = signal<MovementResponse[]>([]);
  protected readonly warehouses = signal<WarehouseResponse[]>([]);
  protected readonly total = signal(0);
  protected readonly page = signal(0);
  protected readonly error = signal<string | null>(null);
  protected warehouseId = '';

  constructor() {
    inject(MagazzinoMagazziniService)
      .warehouseList()
      .subscribe({ next: (list) => this.warehouses.set(list) });
    this.load(0);
  }

  protected load(page: number): void {
    this.api
      .stockMovements({ warehouseId: this.warehouseId || null, page, size: PAGE_SIZE })
      .subscribe({
        next: (result) => {
          this.movements.set(result.items);
          this.total.set(result.total);
          this.page.set(result.page);
        },
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }
}
