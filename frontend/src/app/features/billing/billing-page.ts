import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { billsServicesOnly } from '@core/auth/home-path';
import { EcommerceNav } from '@shared/components/ecommerce-nav/ecommerce-nav';
import { BillingSettingsSection } from './sections/billing-settings-section';
import { DocumentsSection } from './sections/documents-section';
import { ReceiptsSection } from './sections/receipts-section';
import { SeriesSection } from './sections/series-section';
import { VatRulesSection } from './sections/vat-rules-section';

type Tab = 'documenti' | 'corrispettivi' | 'dati' | 'sezionali' | 'iva';

/** Fatturazione: documenti e invio allo SDI, corrispettivi, dati fiscali, sezionali e IVA per paese. */
@Component({
  selector: 'app-billing-page',
  imports: [
    EcommerceNav,
    DocumentsSection,
    ReceiptsSection,
    BillingSettingsSection,
    SeriesSection,
    VatRulesSection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <app-ecommerce-nav />
      <div class="page-header"><h1>Fatturazione</h1></div>
      <div class="tabs" role="tablist">
        @for (t of tabs(); track t.id) {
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
        @case ('documenti') {
          <app-documents-section (configure)="tab.set('dati')" />
        }
        @case ('corrispettivi') {
          <app-receipts-section />
        }
        @case ('dati') {
          <app-billing-settings-section />
        }
        @case ('sezionali') {
          <app-series-section />
        }
        @case ('iva') {
          <app-vat-rules-section />
        }
      }
    </section>
  `,
})
export class BillingPage {
  private readonly session = inject(AuthSession);

  protected readonly tab = signal<Tab>('documenti');
  protected readonly tabs = computed(() => {
    const manage = this.session.can('INVOICES_MANAGE');
    const shop = !billsServicesOnly(this.session);
    const all: { id: Tab; label: string; allowed: boolean }[] = [
      { id: 'documenti', label: 'Fatture', allowed: true },
      { id: 'corrispettivi', label: 'Corrispettivi', allowed: shop },
      { id: 'dati', label: 'Dati fiscali', allowed: manage },
      { id: 'sezionali', label: 'Sezionali', allowed: manage },
      { id: 'iva', label: 'IVA per paese', allowed: this.session.can('STOREFRONT_MANAGE') },
    ];
    return all.filter((t) => t.allowed);
  });
}
