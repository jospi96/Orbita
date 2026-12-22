import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  StockRowResponse,
  SupplierItemResponse,
  SupplierRequest,
  SupplierResponse,
} from '@core/api/generated/models';
import { MagazzinoFornitoriService, MagazzinoGiacenzeService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatMoney } from '@shared/util/format';
import { OrderFormatEditor } from './order-format-editor';

function emptySupplier(): SupplierRequest {
  return { name: '', email: undefined, phone: undefined, vatNumber: undefined, active: true };
}

interface ItemDraft {
  supplierCode: string;
  purchasePrice: number | null;
  leadTimeDays: number;
  preferred: boolean;
}

/** Fornitori e articoli che vendono: codice del fornitore, prezzo d'acquisto, giorni di consegna. */
@Component({
  selector: 'app-suppliers-section',
  imports: [FormsModule, Alert, OrderFormatEditor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="card stack">
        <h2>Fornitori</h2>
        <table class="table">
          <thead>
            <tr>
              <th>Nome</th>
              <th>Email</th>
              <th>Telefono</th>
              <th>Partita IVA</th>
              <th>Attivo</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (s of suppliers(); track s.id) {
              @if (editing() === s.id) {
                <tr>
                  <td><input aria-label="Nome" maxlength="150" [(ngModel)]="draft.name" /></td>
                  <td><input aria-label="Email" type="email" [(ngModel)]="draft.email" /></td>
                  <td><input aria-label="Telefono" [(ngModel)]="draft.phone" /></td>
                  <td><input aria-label="Partita IVA" [(ngModel)]="draft.vatNumber" /></td>
                  <td><input type="checkbox" aria-label="Attivo" [(ngModel)]="draft.active" /></td>
                  <td class="actions">
                    <button class="btn btn--small btn--primary" type="button" (click)="save(s)">
                      Salva
                    </button>
                    <button
                      class="btn btn--small btn--ghost"
                      type="button"
                      (click)="editing.set(null)"
                    >
                      Annulla
                    </button>
                  </td>
                </tr>
              } @else {
                <tr [class.selected]="selected()?.id === s.id">
                  <td>{{ s.name }}</td>
                  <td>{{ s.email ?? '' }}</td>
                  <td>{{ s.phone ?? '' }}</td>
                  <td>{{ s.vatNumber ?? '' }}</td>
                  <td>{{ s.active ? 'Sì' : 'No' }}</td>
                  <td class="actions">
                    <button class="btn btn--small btn--ghost" type="button" (click)="select(s)">
                      Articoli
                    </button>
                    <button class="btn btn--small btn--ghost" type="button" (click)="edit(s)">
                      Modifica
                    </button>
                  </td>
                </tr>
              }
            } @empty {
              <tr>
                <td colspan="6" class="muted">Nessun fornitore.</td>
              </tr>
            }
          </tbody>
        </table>
        <form class="row" (ngSubmit)="create()">
          <label class="field">
            Nuovo fornitore
            <input name="name" required maxlength="150" [(ngModel)]="created.name" />
          </label>
          <label class="field">
            Email ordini
            <input name="email" type="email" [(ngModel)]="created.email" />
          </label>
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="busy() || !created.name.trim()"
          >
            Aggiungi
          </button>
        </form>
      </div>

      @if (selected(); as supplier) {
        <div class="card stack">
          <h2>Articoli di {{ supplier.name }}</h2>
          <table class="table">
            <thead>
              <tr>
                <th>Variante</th>
                <th>Codice fornitore</th>
                <th class="num">Prezzo d'acquisto</th>
                <th class="num">Giorni di consegna</th>
                <th>Abituale</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              @for (i of items(); track i.id) {
                <tr>
                  <td>
                    <strong>{{ i.variantCode }}</strong>
                    <div class="muted">{{ i.title }}{{ i.label ? ' · ' + i.label : '' }}</div>
                  </td>
                  <td>{{ i.supplierCode ?? '' }}</td>
                  <td class="num">
                    {{ i.purchasePrice === null ? '' : money(i.purchasePrice, 'EUR', 4) }}
                  </td>
                  <td class="num">{{ i.leadTimeDays }}</td>
                  <td>{{ i.preferred ? 'Sì' : '' }}</td>
                  <td class="actions">
                    <button
                      class="btn btn--small btn--danger"
                      type="button"
                      (click)="removeItem(i)"
                    >
                      Togli
                    </button>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="6" class="muted">Nessun articolo per questo fornitore.</td>
                </tr>
              }
            </tbody>
          </table>
          <form class="row" (ngSubmit)="searchVariants()">
            <label class="field grow">
              Aggiungi un articolo: cerca la variante
              <input name="q" [(ngModel)]="query" />
            </label>
            <button class="btn btn--ghost" type="submit">Cerca</button>
          </form>
          @if (candidates().length) {
            <table class="table">
              <tbody>
                @for (v of candidates(); track v.variantId) {
                  <tr>
                    <td>
                      <strong>{{ v.variantCode }}</strong>
                      <div class="muted">{{ v.title }}{{ v.label ? ' · ' + v.label : '' }}</div>
                    </td>
                    @if (adding() === v.variantId) {
                      <td>
                        <input
                          aria-label="Codice fornitore"
                          placeholder="Codice fornitore"
                          [(ngModel)]="itemDraft.supplierCode"
                        />
                      </td>
                      <td>
                        <input
                          class="narrow"
                          type="number"
                          min="0"
                          step="0.01"
                          aria-label="Prezzo d'acquisto"
                          placeholder="Prezzo"
                          [(ngModel)]="itemDraft.purchasePrice"
                        />
                      </td>
                      <td>
                        <input
                          class="narrow"
                          type="number"
                          min="0"
                          aria-label="Giorni di consegna"
                          [(ngModel)]="itemDraft.leadTimeDays"
                        />
                      </td>
                      <td>
                        <label class="check">
                          <input type="checkbox" [(ngModel)]="itemDraft.preferred" />
                          Abituale
                        </label>
                      </td>
                      <td class="actions">
                        <button
                          class="btn btn--small btn--primary"
                          type="button"
                          (click)="saveItem(supplier, v)"
                        >
                          Salva
                        </button>
                      </td>
                    } @else {
                      <td colspan="5" class="actions">
                        <button
                          class="btn btn--small btn--ghost"
                          type="button"
                          (click)="startAdding(v)"
                        >
                          Aggiungi
                        </button>
                      </td>
                    }
                  </tr>
                }
              </tbody>
            </table>
          }
        </div>
        <app-order-format-editor [supplierId]="supplier.id" />
      }
    </div>
  `,
  styles: `
    .actions {
      text-align: right;
      white-space: nowrap;
    }
    .num {
      text-align: right;
    }
    .narrow {
      width: 6rem;
    }
    .grow {
      flex: 1;
    }
    .check {
      display: flex;
      gap: 0.35rem;
      align-items: center;
    }
    .selected td {
      background: color-mix(in srgb, var(--color-primary) 6%, transparent);
    }
  `,
})
export class SuppliersSection {
  protected readonly money = formatMoney;
  private readonly api = inject(MagazzinoFornitoriService);
  private readonly stockApi = inject(MagazzinoGiacenzeService);

  protected readonly suppliers = signal<SupplierResponse[]>([]);
  protected readonly selected = signal<SupplierResponse | null>(null);
  protected readonly items = signal<SupplierItemResponse[]>([]);
  protected readonly candidates = signal<StockRowResponse[]>([]);
  protected readonly editing = signal<string | null>(null);
  protected readonly adding = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected draft: SupplierRequest = emptySupplier();
  protected created: SupplierRequest = emptySupplier();
  protected itemDraft: ItemDraft = {
    supplierCode: '',
    purchasePrice: null,
    leadTimeDays: 7,
    preferred: true,
  };
  protected query = '';

  constructor() {
    this.api.supplierList().subscribe({
      next: (list) => this.suppliers.set(list),
      error: (e: unknown) => this.fail(e),
    });
  }

  protected edit(s: SupplierResponse): void {
    this.editing.set(s.id);
    this.draft = {
      name: s.name,
      email: s.email ?? undefined,
      phone: s.phone ?? undefined,
      vatNumber: s.vatNumber ?? undefined,
      notes: s.notes ?? undefined,
      active: s.active,
    };
  }

  protected create(): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.supplierCreate({ body: clean(this.created) }).subscribe({
      next: (s) => {
        this.busy.set(false);
        this.created = emptySupplier();
        this.suppliers.update((list) => sortByName([...list, s]));
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected save(s: SupplierResponse): void {
    this.api.supplierUpdate({ id: s.id, body: clean(this.draft) }).subscribe({
      next: (updated) => {
        this.editing.set(null);
        this.suppliers.update((list) =>
          sortByName(list.map((x) => (x.id === updated.id ? updated : x))),
        );
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected select(s: SupplierResponse): void {
    this.selected.set(s);
    this.candidates.set([]);
    this.adding.set(null);
    this.api.supplierItems({ supplierId: s.id }).subscribe({
      next: (list) => this.items.set(list),
      error: (e: unknown) => this.fail(e),
    });
  }

  protected searchVariants(): void {
    this.stockApi.stockOverview({ q: this.query.trim() || null, page: 0, size: 20 }).subscribe({
      next: (page) => this.candidates.set(page.items),
      error: (e: unknown) => this.fail(e),
    });
  }

  protected startAdding(v: StockRowResponse): void {
    this.itemDraft = { supplierCode: '', purchasePrice: null, leadTimeDays: 7, preferred: true };
    this.adding.set(v.variantId);
  }

  protected saveItem(supplier: SupplierResponse, v: StockRowResponse): void {
    this.api
      .supplierSaveItem({
        body: {
          supplierId: supplier.id,
          variantId: v.variantId,
          supplierCode: this.itemDraft.supplierCode.trim() || undefined,
          purchasePrice: this.itemDraft.purchasePrice ?? undefined,
          leadTimeDays: this.itemDraft.leadTimeDays,
          preferred: this.itemDraft.preferred,
        },
      })
      .subscribe({
        next: () => {
          this.adding.set(null);
          this.select(supplier);
        },
        error: (e: unknown) => this.fail(e),
      });
  }

  protected removeItem(item: SupplierItemResponse): void {
    this.api.supplierDeleteItem({ id: item.id }).subscribe({
      next: () => this.items.update((list) => list.filter((i) => i.id !== item.id)),
      error: (e: unknown) => this.fail(e),
    });
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}

function clean(s: SupplierRequest): SupplierRequest {
  return {
    ...s,
    name: s.name.trim(),
    email: s.email?.trim() || undefined,
    phone: s.phone?.trim() || undefined,
    vatNumber: s.vatNumber?.trim() || undefined,
  };
}

function sortByName(list: SupplierResponse[]): SupplierResponse[] {
  return [...list].sort((a, b) => a.name.localeCompare(b.name));
}
