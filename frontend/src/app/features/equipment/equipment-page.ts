import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { DeliveriesSection } from './sections/deliveries-section';
import { EquipmentSetupSection } from './sections/equipment-setup-section';
import { InUseSection } from './sections/in-use-section';
import { LicensesSection } from './sections/licenses-section';

type Tab = 'consegne' | 'uso' | 'licenze' | 'impostazioni';

/** Hardware e licenze dati alle persone: consegne, restituzioni, posti e rinnovi. */
@Component({
  selector: 'app-equipment-page',
  imports: [DeliveriesSection, InUseSection, LicensesSection, EquipmentSetupSection],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <div class="page-header">
        <h1>Dotazioni</h1>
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
        @case ('consegne') {
          <app-deliveries-section />
        }
        @case ('uso') {
          <app-in-use-section />
        }
        @case ('licenze') {
          <app-licenses-section />
        }
        @case ('impostazioni') {
          <app-equipment-setup-section />
        }
      }
    </section>
  `,
})
export class EquipmentPage {
  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'consegne', label: 'Da consegnare' },
    { id: 'uso', label: 'In uso' },
    { id: 'licenze', label: 'Licenze' },
    { id: 'impostazioni', label: 'Impostazioni' },
  ];
  protected readonly tab = signal<Tab>('consegne');
}
