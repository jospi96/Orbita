import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { InventorySettingsSection } from './sections/inventory-settings-section';
import { LotsSection } from './sections/lots-section';
import { PurchaseOrdersSection } from './sections/purchase-orders-section';
import { ReorderSection } from './sections/reorder-section';
import { SuppliersSection } from './sections/suppliers-section';
import { NewPurchaseOrderSection } from './sections/new-purchase-order-section';
import { MovementsSection } from './sections/movements-section';
import { StockSection } from './sections/stock-section';
import { WarehousesSection } from './sections/warehouses-section';

type Tab =
  | 'giacenze'
  | 'movimenti'
  | 'riordino'
  | 'nuovo-ordine'
  | 'ordini'
  | 'fornitori'
  | 'lotti'
  | 'magazzini'
  | 'impostazioni';

/** Back office del magazzino: giacenze, movimenti, riordino, fornitori, lotti, magazzini e impostazioni. */
@Component({
  selector: 'app-inventory-page',
  imports: [
    StockSection,
    MovementsSection,
    ReorderSection,
    NewPurchaseOrderSection,
    PurchaseOrdersSection,
    SuppliersSection,
    LotsSection,
    WarehousesSection,
    InventorySettingsSection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <div class="page-header">
        <h1>Magazzino</h1>
      </div>
      <div class="tabs" role="tablist">
        @for (t of tabs; track t.id) {
          <button
            type="button"
            role="tab"
            [attr.aria-selected]="tab() === t.id"
            (click)="selectTab(t.id)"
          >
            {{ t.label }}
          </button>
        }
      </div>
      @switch (tab()) {
        @case ('giacenze') {
          <app-stock-section />
        }
        @case ('movimenti') {
          <app-movements-section />
        }
        @case ('riordino') {
          <app-reorder-section (orderCreated)="openOrder($event)" />
        }
        @case ('nuovo-ordine') {
          <app-new-purchase-order-section [editId]="orderToEdit()" (created)="openOrder($event)" />
        }
        @case ('ordini') {
          <app-purchase-orders-section [openId]="orderToOpen()" (edit)="editOrder($event)" />
        }
        @case ('fornitori') {
          <app-suppliers-section />
        }
        @case ('lotti') {
          <app-lots-section />
        }
        @case ('magazzini') {
          <app-warehouses-section />
        }
        @case ('impostazioni') {
          <app-inventory-settings-section />
        }
      }
    </section>
  `,
})
export class InventoryPage {
  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'giacenze', label: 'Giacenze' },
    { id: 'movimenti', label: 'Movimenti' },
    { id: 'riordino', label: 'Riordino' },
    { id: 'nuovo-ordine', label: 'Nuovo ordine fornitore' },
    { id: 'ordini', label: 'Ordini fornitori' },
    { id: 'fornitori', label: 'Fornitori' },
    { id: 'lotti', label: 'Lotti' },
    { id: 'magazzini', label: 'Magazzini' },
    { id: 'impostazioni', label: 'Impostazioni' },
  ];
  protected readonly tab = signal<Tab>('giacenze');
  protected readonly orderToOpen = signal<string | null>(null);
  protected readonly orderToEdit = signal<string | null>(null);

  /** Dal riordino o dal nuovo ordine: apre la bozza appena creata negli ordini ai fornitori. */
  protected openOrder(id: string): void {
    this.orderToEdit.set(null);
    this.orderToOpen.set(id);
    this.tab.set('ordini');
  }

  protected selectTab(id: Tab): void {
    if (id === 'nuovo-ordine') {
      this.orderToEdit.set(null);
    }
    this.tab.set(id);
  }

  /** Bozza da modificare: si apre nella scheda del nuovo ordine. */
  protected editOrder(id: string): void {
    this.orderToEdit.set(id);
    this.tab.set('nuovo-ordine');
  }
}
