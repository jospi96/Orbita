import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { StorefrontResponse } from '@core/api/generated/models';
import { problemMessage } from '@core/errors/problem-message';
import { MarketingService } from '@core/api/generated/services';
import { EcommerceNav } from '@shared/components/ecommerce-nav/ecommerce-nav';
import { Alert } from '@shared/ui/alert/alert';
import { CampaignsSection } from './sections/campaigns-section';
import { CartRemindersSection } from './sections/cart-reminders-section';
import { ContactsSection } from './sections/contacts-section';
import { MarketingSettingsSection } from './sections/marketing-settings-section';

type Tab = 'newsletter' | 'iscritti' | 'carrelli' | 'impostazioni';

/** Newsletter, iscritti e promemoria dei carrelli abbandonati. */
@Component({
  selector: 'app-marketing-page',
  imports: [
    Alert,
    EcommerceNav,
    CampaignsSection,
    ContactsSection,
    CartRemindersSection,
    MarketingSettingsSection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <app-ecommerce-nav />
      <div class="page-header"><h1>Marketing</h1></div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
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
        @case ('newsletter') {
          <app-campaigns-section [storefronts]="storefronts()" />
        }
        @case ('iscritti') {
          <app-contacts-section [storefronts]="storefronts()" />
        }
        @case ('carrelli') {
          <app-cart-reminders-section (configure)="tab.set('impostazioni')" />
        }
        @case ('impostazioni') {
          <app-marketing-settings-section />
        }
      }
    </section>
  `,
})
export class MarketingPage {
  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'newsletter', label: 'Newsletter' },
    { id: 'iscritti', label: 'Iscritti' },
    { id: 'carrelli', label: 'Carrelli abbandonati' },
    { id: 'impostazioni', label: 'Impostazioni' },
  ];
  protected readonly tab = signal<Tab>('newsletter');
  protected readonly storefronts = signal<StorefrontResponse[]>([]);
  protected readonly error = signal<string | null>(null);

  constructor() {
    inject(MarketingService)
      .marketingStorefronts()
      .subscribe({
        next: (list) => this.storefronts.set(list),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }
}
