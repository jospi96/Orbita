import { EcommerceNav } from '@shared/components/ecommerce-nav/ecommerce-nav';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthSession } from '@core/auth/auth-session';
import { Permission } from '@core/auth/auth.models';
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
        @for (t of tabs(); track t.id) {
          <button
            type="button"
            role="tab"
            [attr.aria-selected]="tab() === t.id"
            (click)="open(t.id)"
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
  private readonly session = inject(AuthSession);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly allTabs: readonly { id: Tab; label: string; permission: Permission }[] = [
    { id: 'ordini', label: 'Ordini', permission: 'ORDERS_MANAGE' },
    { id: 'preventivi', label: 'Preventivi', permission: 'QUOTES_MANAGE' },
    { id: 'resi', label: 'Resi', permission: 'ORDERS_MANAGE' },
    { id: 'spedizioni', label: 'Spedizioni', permission: 'STOREFRONT_MANAGE' },
    { id: 'ritiro', label: 'Ritiro in sede', permission: 'STOREFRONT_MANAGE' },
    { id: 'sconti', label: 'Sconti', permission: 'DISCOUNTS_MANAGE' },
    { id: 'regole', label: 'Stati, resi e avvisi', permission: 'STOREFRONT_MANAGE' },
    { id: 'insegne', label: 'Insegne e footer', permission: 'STOREFRONT_MANAGE' },
    { id: 'menu', label: 'Menu', permission: 'STOREFRONT_MANAGE' },
    { id: 'recensioni', label: 'Recensioni', permission: 'STOREFRONT_MANAGE' },
    { id: 'opinioni', label: 'Dicono di noi', permission: 'STOREFRONT_MANAGE' },
  ];

  protected readonly tabs = computed(() =>
    this.allTabs.filter((t) => this.session.can(t.permission)),
  );
  protected readonly tab = signal<Tab>(this.tabs()[0]?.id ?? 'ordini');

  /** Cambia scheda e chiude l'ordine aperto: la scheda Ordini riparte sempre dalla lista. */
  protected open(tab: Tab): void {
    this.tab.set(tab);
    if (this.route.snapshot.queryParamMap.has('ordine')) {
      void this.router.navigate([], {
        relativeTo: this.route,
        queryParams: { ordine: null },
        queryParamsHandling: 'merge',
      });
    }
  }
}
