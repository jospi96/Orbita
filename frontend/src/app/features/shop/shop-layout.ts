import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { ShopMenuNode } from '@core/api/generated/models';
import { ThemeService } from '@core/theme/theme.service';
import { Alert } from '@shared/ui/alert/alert';
import { Icon } from '@shared/ui/icon/icon';
import { ShopAccountState } from './shop-account.state';
import { ShopNewsletter } from './shop-newsletter';
import { ShopState } from './shop.state';

/**
 * Layout del negozio online: testata con menu, ricerca, lingua, valuta e carrello; in fondo il
 * footer con i dati dell'azienda. Colori, font e logo sono quelli del tema dell'azienda.
 */
@Component({
  selector: 'app-shop-layout',
  imports: [RouterOutlet, RouterLink, FormsModule, Alert, Icon, ShopNewsletter],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="shop">
      <header class="bar">
        <div class="bar-inner">
          <a class="brand" [routerLink]="shop.base">
            @if (theme.logoUrl(); as logo) {
              <img [src]="logo" alt="" />
            }
            <span>{{ shop.storefront()?.name ?? theme.brandName() }}</span>
          </a>
          <form class="search" role="search" (ngSubmit)="search()">
            <app-icon name="search" />
            <input
              name="q"
              type="search"
              [attr.aria-label]="shop.t('Cerca nel negozio')"
              [placeholder]="shop.t('Cerca un prodotto')"
              [(ngModel)]="query"
            />
          </form>
          <div class="tools">
            @if (shop.storefront(); as sf) {
              @if (sf.languages.length > 1) {
                <select
                  [attr.aria-label]="shop.t('Lingua')"
                  [ngModel]="shop.language()"
                  (ngModelChange)="shop.setLanguage($event)"
                >
                  @for (l of sf.languages; track l) {
                    <option [value]="l">{{ l.toUpperCase() }}</option>
                  }
                </select>
              }
              @if (sf.currencies.length > 1) {
                <select
                  [attr.aria-label]="shop.t('Valuta')"
                  [ngModel]="shop.currency()"
                  (ngModelChange)="shop.setCurrency($event)"
                >
                  @for (c of sf.currencies; track c) {
                    <option [value]="c">{{ c }}</option>
                  }
                </select>
              }
            }
            @if (shop.storefront()?.accountsEnabled) {
              <a class="account" [routerLink]="[shop.base, 'account']">
                <app-icon name="user" />
                <span>{{ account.account()?.firstName ?? shop.t('Accedi') }}</span>
              </a>
            }
            <a
              class="cart"
              [routerLink]="[shop.base, 'cart']"
              [attr.aria-label]="shop.t('Carrello')"
            >
              <app-icon name="cart" />
              @if (shop.cartCount()) {
                <span class="count">{{ shop.cartCount() }}</span>
              }
            </a>
          </div>
        </div>
      </header>
      @if (shop.storefront()?.menu; as menu) {
        <nav class="menu" [attr.aria-label]="shop.t('Menu del negozio')">
          <div class="menu-inner">
            @for (item of menu; track item.label) {
              <div class="item">
                @if (item.external) {
                  <a [href]="item.path">{{ item.label }}</a>
                } @else {
                  <a [routerLink]="link(item)">{{ item.label }}</a>
                }
                @if (item.children.length) {
                  <div class="sub">
                    @for (child of item.children; track child.label) {
                      <a [routerLink]="link(child)">{{ child.label }}</a>
                      @for (grand of child.children; track grand.label) {
                        <a class="grand" [routerLink]="link(grand)">{{ grand.label }}</a>
                      }
                    }
                  </div>
                }
              </div>
            }
          </div>
        </nav>
      }
      <main class="content">
        @if (shop.error(); as message) {
          <app-alert>{{ message }}</app-alert>
        } @else {
          <router-outlet />
        }
      </main>
      @if (shop.storefront()?.footer; as footer) {
        <footer class="footer">
          <div class="footer-inner">
            <div>
              @if (footer.companyName) {
                <strong>{{ footer.companyName }}</strong>
              }
              @if (footer.address) {
                <div>{{ footer.address }}</div>
              }
              @if (footer.vatId) {
                <div>{{ shop.t('P.IVA {0}', footer.vatId) }}</div>
              }
            </div>
            <div>
              @if (footer.email) {
                <div>
                  <a [href]="'mailto:' + footer.email">{{ footer.email }}</a>
                </div>
              }
              @if (footer.phone) {
                <div>{{ footer.phone }}</div>
              }
            </div>
            <app-shop-newsletter />
            @if (footer.text) {
              <p class="note">{{ footer.text }}</p>
            }
          </div>
        </footer>
      }
    </div>
  `,
  styles: `
    .shop {
      --shell: 78rem;
      min-height: 100vh;
      display: flex;
      flex-direction: column;
      background: var(--color-surface);
      color: var(--color-text);
      font-family: var(--font-family);
    }
    .bar-inner,
    .menu-inner,
    .content,
    .footer-inner {
      width: 100%;
      max-width: var(--shell);
      margin: 0 auto;
      padding-inline: 1.5rem;
    }
    .bar-inner {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 0.75rem 2rem;
      padding-block: 1rem;
    }
    .bar a {
      color: inherit;
      text-decoration: none;
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 0.6rem;
      font-weight: 700;
      font-size: 1.3rem;
      letter-spacing: -0.02em;
    }
    .brand img {
      height: 2.25rem;
    }
    .search {
      position: relative;
      flex: 1;
      min-width: 10rem;
      max-width: 30rem;
    }
    .search app-icon {
      position: absolute;
      top: 50%;
      left: 0.75rem;
      transform: translateY(-50%);
      color: var(--color-muted);
      font-size: 1.1rem;
      pointer-events: none;
    }
    .search input[type='search'] {
      padding-left: 2.4rem;
      border-color: transparent;
      background: color-mix(in srgb, var(--color-text) 5%, var(--color-surface));
    }
    .tools {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      margin-left: auto;
    }
    /* Lingua e valuta discrete, il carrello ben visibile. */
    .tools select:not([multiple]) {
      width: auto;
      min-width: 0;
      min-height: 2.25rem;
      padding: 0.1rem 1.5rem 0.1rem 0.5rem;
      border-color: transparent;
      background-position: right 0.25rem center;
      font-size: 0.85rem;
    }
    .account,
    .cart {
      display: inline-flex;
      align-items: center;
      gap: 0.4rem;
      min-height: 2.5rem;
      padding: 0 0.6rem;
      border-radius: var(--radius);
      font-size: 0.925rem;
      font-weight: 500;
    }
    .account:hover,
    .cart:hover {
      background: var(--color-hover);
    }
    .cart {
      position: relative;
      font-size: 1rem;
    }
    .cart app-icon {
      font-size: 1.5rem;
    }
    .count {
      position: absolute;
      top: 0;
      right: 0;
      min-width: 1.15rem;
      padding: 0 0.25rem;
      border-radius: 999px;
      background: var(--color-primary);
      color: var(--color-on-primary);
      font-size: 0.75rem;
      font-weight: 600;
      line-height: 1.15rem;
      text-align: center;
    }
    .menu {
      border-block: 1px solid var(--color-border);
    }
    .menu-inner {
      display: flex;
      flex-wrap: wrap;
      gap: 0 1.75rem;
    }
    .item {
      position: relative;
    }
    .item > a {
      display: block;
      padding: 0.75rem 0;
      color: var(--color-text);
      font-weight: 500;
      text-decoration: none;
    }
    .item:hover > a,
    .item:focus-within > a {
      color: var(--color-primary);
      box-shadow: inset 0 -2px var(--color-primary);
    }
    .sub {
      display: none;
      position: absolute;
      z-index: 5;
      top: 100%;
      left: -0.9rem;
      min-width: 13rem;
      background: var(--color-surface);
      border: 1px solid var(--color-border);
      border-radius: 0 0 var(--radius) var(--radius);
      box-shadow: 0 12px 28px rgb(15 23 28 / 12%);
      padding: 0.4rem 0;
    }
    .item:hover .sub,
    .item:focus-within .sub {
      display: block;
    }
    .sub a {
      display: block;
      padding: 0.45rem 0.9rem;
      color: var(--color-text);
      text-decoration: none;
    }
    .sub a.grand {
      padding-left: 1.8rem;
      color: var(--color-muted);
      font-size: 0.9em;
    }
    .sub a:hover {
      background: var(--color-hover);
    }
    .content {
      flex: 1;
      padding-block: 2rem 4rem;
    }
    .footer {
      background: var(--color-secondary);
      color: var(--color-on-secondary);
      font-size: 0.9rem;
      line-height: 1.7;
    }
    .footer-inner {
      display: flex;
      flex-wrap: wrap;
      gap: 1.5rem 5rem;
      padding-block: 2.5rem;
    }
    .footer strong {
      font-weight: 600;
    }
    .footer a {
      color: inherit;
    }
    .note {
      flex-basis: 100%;
      margin: 0;
      padding-top: 1.25rem;
      border-top: 1px solid color-mix(in srgb, currentColor 18%, transparent);
    }
    @media (max-width: 640px) {
      .bar-inner,
      .menu-inner,
      .content,
      .footer-inner {
        padding-inline: 1rem;
      }
      .search {
        order: 1;
        flex-basis: 100%;
        max-width: none;
      }
      .bar-inner {
        gap: 0.75rem 0.5rem;
      }
      .tools {
        gap: 0;
      }
      .account span {
        display: none;
      }
      .menu-inner {
        flex-wrap: nowrap;
        overflow-x: auto;
      }
      .item > a {
        white-space: nowrap;
      }
      /* Il menu scorre di lato: le sottovoci si raggiungono dalla pagina della categoria. */
      .item:hover .sub,
      .item:focus-within .sub {
        display: none;
      }
    }
  `,
})
export class ShopLayout {
  protected readonly shop = inject(ShopState);
  protected readonly account = inject(ShopAccountState);
  protected readonly theme = inject(ThemeService);
  private readonly router = inject(Router);
  protected query = '';

  constructor() {
    this.shop.load();
    this.account.restore();
  }

  protected link(node: ShopMenuNode): string[] {
    return node.path ? [this.shop.base, ...node.path.split('/')] : [this.shop.base];
  }

  protected search(): void {
    const q = this.query.trim();
    if (q) {
      void this.router.navigate([this.shop.base, 'search'], { queryParams: { q } });
    }
  }
}
