import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthSession } from '@core/auth/auth-session';
import { CATALOG_PERMISSIONS, SHOP_PERMISSIONS, billsServicesOnly } from '@core/auth/home-path';

/**
 * Sotto-sezioni di "E-commerce": negozio online, catalogo prodotti, fatturazione, marketing, integrazioni e report. Compare in cima
 * alle pagine e mostra solo le voci che l'utente puo' aprire.
 */
@Component({
  selector: 'app-ecommerce-nav',
  imports: [RouterLink, RouterLinkActive],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (links().length > 1 && !servicesOnly()) {
      <nav class="ecommerce-nav" aria-label="E-commerce">
        @for (l of links(); track l.path) {
          <a [routerLink]="l.path" routerLinkActive="active">{{ l.label }}</a>
        }
      </nav>
    }
  `,
  styles: `
    .ecommerce-nav {
      display: flex;
      gap: 0.25rem;
      margin-bottom: 1rem;
      border-bottom: 1px solid color-mix(in srgb, var(--color-text) 15%, transparent);
    }
    a {
      padding: 0.5rem 0.9rem;
      color: var(--color-text);
      text-decoration: none;
      border-bottom: 3px solid transparent;
      margin-bottom: -1px;
    }
    a.active {
      border-bottom-color: var(--color-primary);
      color: var(--color-primary);
      font-weight: 600;
    }
  `,
})
export class EcommerceNav {
  private readonly session = inject(AuthSession);

  /** Senza negozio catalogo e fatture non sono parti della stessa sezione. */
  protected readonly servicesOnly = computed(() => billsServicesOnly(this.session));

  protected readonly links = computed(() =>
    [
      {
        path: '/ecommerce/negozio',
        label: 'Negozio online',
        allowed: this.session.canAny(SHOP_PERMISSIONS),
      },
      {
        path: '/ecommerce/catalogo',
        label: 'Catalogo',
        allowed: this.session.canAny(CATALOG_PERMISSIONS),
      },
      {
        path: '/ecommerce/fatturazione',
        label: 'Fatturazione',
        allowed: this.session.can('INVOICES_READ'),
      },
      {
        path: '/ecommerce/marketing',
        label: 'Marketing',
        allowed: this.session.can('MARKETING_MANAGE'),
      },
      {
        path: '/ecommerce/integrazioni',
        label: 'Integrazioni',
        allowed: this.session.can('INTEGRATIONS_MANAGE'),
      },
      {
        path: '/ecommerce/report',
        label: 'Report',
        allowed: this.session.can('REPORTS_VIEW'),
      },
    ].filter((l) => l.allowed),
  );
}
