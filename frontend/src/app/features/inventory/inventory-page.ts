import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { InventorySettingsSection } from './sections/inventory-settings-section';
import { MovementsSection } from './sections/movements-section';
import { StockSection } from './sections/stock-section';
import { WarehousesSection } from './sections/warehouses-section';

type Tab = 'giacenze' | 'movimenti' | 'magazzini' | 'impostazioni';

/** Back office del magazzino: giacenze, storico dei movimenti, magazzini e impostazioni. */
@Component({
  selector: 'app-inventory-page',
  imports: [StockSection, MovementsSection, WarehousesSection, InventorySettingsSection],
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
            (click)="tab.set(t.id)"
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
    { id: 'magazzini', label: 'Magazzini' },
    { id: 'impostazioni', label: 'Impostazioni' },
  ];
  protected readonly tab = signal<Tab>('giacenze');
}
