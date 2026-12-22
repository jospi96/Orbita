import { EcommerceNav } from '@shared/components/ecommerce-nav/ecommerce-nav';
import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { DiscountCodesSection } from './sections/discount-codes-section';
import { DiscountRulesSection } from './sections/discount-rules-section';
import { MenuSection } from './sections/menu-section';
import { OrdersSection } from './sections/orders-section';
import { OrderSettingsSection } from './sections/order-settings-section';
import { PickupSection } from './sections/pickup-section';
import { QuotesSection } from './sections/quotes-section';
import { ReturnsSection } from './sections/returns-section';
import { ReviewsSection } from './sections/reviews-section';
import { ShippingSection } from './sections/shipping-section';
import { StorefrontsSection } from './sections/storefronts-section';
import { TestimonialsSection } from './sections/testimonials-section';

type Tab =
  | 'ordini'
  | 'preventivi'
  | 'resi'
  | 'regole'
  | 'sconti'
  | 'insegne'
  | 'menu'
  | 'opinioni'
  | 'recensioni'
  | 'spedizioni'
  | 'ritiro';

/** Back office del negozio online: ordini, preventivi, resi, spedizioni, ritiro in sede, sconti, insegne e domini, menu, "Dicono di noi". */
@Component({
  selector: 'app-storefront-page',
  imports: [
    EcommerceNav,
    OrdersSection,
    QuotesSection,
    ReturnsSection,
    OrderSettingsSection,
    StorefrontsSection,
    MenuSection,
    TestimonialsSection,
    ReviewsSection,
    ShippingSection,
    PickupSection,
    DiscountCodesSection,
    DiscountRulesSection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <app-ecommerce-nav />
      <div class="page-header">
        <h1>Negozio online</h1>
        <a class="btn btn--ghost" href="/shop" target="_blank" rel="noopener">Apri il negozio</a>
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
        @case ('ordini') {
          <app-orders-section />
        }
        @case ('preventivi') {
          <app-quotes-section />
        }
        @case ('resi') {
          <app-returns-section />
        }
        @case ('regole') {
          <app-order-settings-section />
        }
        @case ('spedizioni') {
          <app-shipping-section />
        }
        @case ('ritiro') {
          <app-pickup-section />
        }
        @case ('sconti') {
          <app-discount-rules-section />
          <app-discount-codes-section />
        }
        @case ('insegne') {
          <app-storefronts-section />
        }
        @case ('menu') {
          <app-menu-section />
        }
        @case ('recensioni') {
          <app-reviews-section />
        }
        @case ('opinioni') {
          <app-testimonials-section />
        }
      }
    </section>
  `,
})
export class StorefrontPage {
  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'ordini', label: 'Ordini' },
    { id: 'preventivi', label: 'Preventivi' },
    { id: 'resi', label: 'Resi' },
    { id: 'spedizioni', label: 'Spedizioni' },
    { id: 'ritiro', label: 'Ritiro in sede' },
    { id: 'sconti', label: 'Sconti' },
    { id: 'regole', label: 'Stati, resi e avvisi' },
    { id: 'insegne', label: 'Insegne e footer' },
    { id: 'menu', label: 'Menu' },
    { id: 'recensioni', label: 'Recensioni' },
    { id: 'opinioni', label: 'Dicono di noi' },
  ];
  protected readonly tab = signal<Tab>('ordini');
}
