import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { EcommerceNav } from '@shared/components/ecommerce-nav/ecommerce-nav';
import { ApiKeysSection } from './sections/api-keys-section';
import { MarketplaceSection } from './sections/marketplace-section';
import { WebhooksSection } from './sections/webhooks-section';

type Tab = 'marketplace' | 'api' | 'webhook';

/** Collegamenti con l'esterno: marketplace e cataloghi, API pubblica e webhook. */
@Component({
  selector: 'app-integrations-page',
  imports: [EcommerceNav, MarketplaceSection, ApiKeysSection, WebhooksSection],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <app-ecommerce-nav />
      <div class="page-header"><h1>Integrazioni</h1></div>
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
        @case ('marketplace') {
          <app-marketplace-section />
        }
        @case ('api') {
          <app-api-keys-section />
        }
        @case ('webhook') {
          <app-webhooks-section />
        }
      }
    </section>
  `,
})
export class IntegrationsPage {
  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'marketplace', label: 'Marketplace e cataloghi' },
    { id: 'api', label: 'API' },
    { id: 'webhook', label: 'Webhook' },
  ];
  protected readonly tab = signal<Tab>('marketplace');
}
