import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PickupPointResponse, WarehouseResponse } from '@core/api/generated/models';
import {
  MagazzinoMagazziniService,
  NegozioOnlineOrdiniESpedizioniService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatMoney } from '@shared/util/format';

interface Draft {
  id: string | null;
  warehouseId: string;
  name: string;
  address: string;
  openingHours: string;
  fee: number;
  position: number;
  active: boolean;
}

/**
 * Punti di ritiro: un magazzino dove il cliente passa a prendere l'ordine. Al checkout la merce si
 * preleva prima da quel magazzino.
 */
@Component({
  selector: 'app-pickup-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="page-header">
        <h2>Ritiro in sede</h2>
        <button
          class="btn btn--primary"
          type="button"
          [disabled]="!warehouses().length"
          (click)="create()"
        >
          Nuovo punto di ritiro
        </button>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <table class="table">
        <tbody>
          @for (p of points(); track p.id) {
            <tr>
              <td>
                <strong>{{ p.name }}</strong> · {{ p.fee > 0 ? money(p.fee) : 'gratis' }}
                @if (!p.active) {
                  <span class="badge">Disattivo</span>
                }
                <div class="muted">{{ p.address }} · magazzino {{ p.warehouseName }}</div>
                @if (p.openingHours) {
                  <div class="muted">{{ p.openingHours }}</div>
                }
              </td>
              <td class="actions">
                <button class="btn btn--small btn--ghost" type="button" (click)="edit(p)">
                  Modifica
                </button>
                <button class="btn btn--small btn--ghost" type="button" (click)="remove(p)">
                  Elimina
                </button>
              </td>
            </tr>
          } @empty {
            <tr>
              <td>Nessun punto di ritiro: il cliente può solo farsi spedire la merce.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    @if (draft(); as d) {
      <form class="card stack" (ngSubmit)="save(d)">
        <h2>{{ d.id ? 'Modifica punto di ritiro' : 'Nuovo punto di ritiro' }}</h2>
        <label class="field">Nome <input name="name" required [(ngModel)]="d.name" /></label>
        <label class="field">
          Magazzino da cui si preleva
          <select name="warehouse" required [(ngModel)]="d.warehouseId">
            @for (w of warehouses(); track w.id) {
              <option [value]="w.id">{{ w.name }}</option>
            }
          </select>
        </label>
        <label class="field"
          >Indirizzo mostrato al cliente <input name="address" required [(ngModel)]="d.address"
        /></label>
        <label class="field"
          >Orari (facoltativi) <input name="hours" [(ngModel)]="d.openingHours"
        /></label>
        <div class="row">
          <label class="field"
            >Costo € <input name="fee" type="number" min="0" step="0.01" [(ngModel)]="d.fee"
          /></label>
          <label class="field"
            >Ordine <input name="position" type="number" [(ngModel)]="d.position"
          /></label>
          <label class="choice">
            <input type="checkbox" name="active" [(ngModel)]="d.active" /> Attivo
          </label>
        </div>
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
          <button class="btn btn--ghost" type="button" (click)="draft.set(null)">Annulla</button>
        </div>
      </form>
    }
  `,
  styles: `
    .row {
      display: flex;
      gap: 0.8rem;
      flex-wrap: wrap;
      align-items: end;
    }
    .choice {
      display: flex;
      gap: 0.5rem;
      align-items: center;
    }
    .card + .card {
      margin-top: 1rem;
    }
  `,
})
export class PickupSection implements OnInit {
  protected readonly money = formatMoney;
  private readonly api = inject(NegozioOnlineOrdiniESpedizioniService);
  private readonly warehouseApi = inject(MagazzinoMagazziniService);

  protected readonly points = signal<PickupPointResponse[]>([]);
  protected readonly warehouses = signal<WarehouseResponse[]>([]);
  protected readonly draft = signal<Draft | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  ngOnInit(): void {
    this.warehouseApi.warehouseList().subscribe({
      next: (list) => this.warehouses.set(list.filter((w) => w.active)),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    this.load();
  }

  protected create(): void {
    const warehouse = this.warehouses()[0];
    this.draft.set({
      id: null,
      warehouseId: warehouse.id,
      name: '',
      address: warehouse.address ?? '',
      openingHours: '',
      fee: 0,
      position: this.points().length + 1,
      active: true,
    });
  }

  protected edit(point: PickupPointResponse): void {
    this.draft.set({ ...point, openingHours: point.openingHours ?? '' });
  }

  protected save(draft: Draft): void {
    const body = {
      warehouseId: draft.warehouseId,
      name: draft.name,
      address: draft.address,
      openingHours: draft.openingHours || undefined,
      fee: Number(draft.fee) || 0,
      position: draft.position,
      active: draft.active,
    };
    this.busy.set(true);
    this.error.set(null);
    const request = draft.id
      ? this.api.shopOrderAdminUpdatePickupPoint({ id: draft.id, body })
      : this.api.shopOrderAdminCreatePickupPoint({ body });
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.draft.set(null);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  protected remove(point: PickupPointResponse): void {
    this.api.shopOrderAdminDeletePickupPoint({ id: point.id }).subscribe({
      next: () => this.load(),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private load(): void {
    this.api.shopOrderAdminPickupPoints().subscribe({
      next: (points) => this.points.set(points),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
