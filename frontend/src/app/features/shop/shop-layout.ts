import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { ShopMenuNode } from '@core/api/generated/models';
import { ThemeService } from '@core/theme/theme.service';
import { Alert } from '@shared/ui/alert/alert';
import { ShopAccountState } from './shop-account.state';
import { ShopState } from './shop.state';

/**
 * Layout del negozio online: testata con menu, ricerca, lingua, valuta e carrello; in fondo il
 * footer con i dati dell'azienda. Colori, font e logo sono quelli del tema dell'azienda.
 */
@Component({
  selector: 'app-shop-layout',
  imports: [RouterOutlet, RouterLink, FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="shop">
      <header class="bar">
        <a class="brand" [routerLink]="shop.base">
          @if (theme.logoUrl(); as logo) {
            <img [src]="logo" alt="" />
          }
          <span>{{ shop.storefront()?.name ?? theme.brandName() }}</span>
        </a>
        <form class="search" role="search" (ngSubmit)="search()">
          <input
            name="q"
            type="search"
            aria-label="Cerca nel negozio"
            placeholder="Cerca"
            [(ngModel)]="query"
          />
        </form>
        <div class="tools">
          @if (shop.storefront(); as sf) {
            @if (sf.languages.length > 1) {
              <select
                aria-label="Lingua"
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
                aria-label="Valuta"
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
            <a class="account" [routerLink]="[shop.base, 'account']">{{
              account.account()?.firstName ?? 'Accedi'
            }}</a>
          }
          <a class="cart" [routerLink]="[shop.base, 'cart']" aria-label="Carrello">
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path
                d="M3 4h2l2.4 10.2a1.5 1.5 0 0 0 1.5 1.1h8.4a1.5 1.5 0 0 0 1.4-1l2.3-6.3H6.2"
                fill="none"
                stroke="currentColor"
                stroke-width="1.8"
                stroke-linecap="round"
                stroke-linejoin="round"
              />
              <circle cx="9.5" cy="19.5" r="1.5" fill="currentColor" />
              <circle cx="17" cy="19.5" r="1.5" fill="currentColor" />
            </svg>
            <span class="count">{{ shop.cartCount() }}</span>
          </a>
        </div>
      </header>
      @if (shop.storefront()?.menu; as menu) {
        <nav class="menu" aria-label="Menu del negozio">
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
          <div>
            @if (footer.companyName) {
              <strong>{{ footer.companyName }}</strong>
            }
            @if (footer.address) {
              <div>{{ footer.address }}</div>
            }
            @if (footer.vatId) {
              <div>P.IVA {{ footer.vatId }}</div>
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
          @if (footer.text) {
            <p class="note">{{ footer.text }}</p>
          }
        </footer>
      }
    </div>
  `,
  styles: `
    .shop {
      min-height: 100vh;
      display: flex;
      flex-direction: column;
      background: var(--color-bg);
      color: var(--color-text);
      font-family: var(--font-family);
    }
    .bar {
      display: flex;
      align-items: center;
      gap: 1rem;
      padding: 0.75rem 1.5rem;
      background: var(--color-primary);
      color: var(--color-on-primary);
      flex-wrap: wrap;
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
      font-size: 1.2rem;
    }
    .brand img {
      height: 2rem;
    }
    .search {
      flex: 1;
      min-width: 10rem;
      max-width: 28rem;
    }
    .search input {
      width: 100%;
    }
    .tools {
      display: flex;
      align-items: center;
      gap: 0.6rem;
      margin-left: auto;
    }
    /* Lingua e valuta discrete, il carrello ben visibile. */
    .tools select {
      padding: 0.1rem 0.25rem;
      font-size: 0.75rem;
      min-width: 0;
      width: auto;
    }
    .cart {
      position: relative;
      display: inline-flex;
      align-items: center;
      padding: 0.15rem;
    }
    .cart svg {
      width: 2.1rem;
      height: 2.1rem;
    }
    .count {
      position: absolute;
      top: -0.3rem;
      right: -0.45rem;
      min-width: 1.15rem;
      padding: 0 0.25rem;
      box-sizing: border-box;
      border-radius: 999px;
      background: var(--color-surface);
      color: var(--color-primary);
      font-size: 0.75rem;
      font-weight: 700;
      line-height: 1.15rem;
      text-align: center;
    }
    .menu {
      display: flex;
      gap: 0.25rem;
      padding: 0 1.5rem;
      background: var(--color-surface);
      border-bottom: 1px solid color-mix(in srgb, var(--color-text) 15%, transparent);
      flex-wrap: wrap;
    }
    .item {
      position: relative;
    }
    .item > a {
      display: block;
      padding: 0.7rem 0.9rem;
      color: var(--color-text);
      text-decoration: none;
    }
    .item:hover > a,
    .item:focus-within > a {
      background: color-mix(in srgb, var(--color-primary) 12%, transparent);
    }
    .sub {
      display: none;
      position: absolute;
      z-index: 5;
      min-width: 12rem;
      background: var(--color-surface);
      border: 1px solid color-mix(in srgb, var(--color-text) 15%, transparent);
      border-radius: var(--radius);
      padding: 0.3rem 0;
    }
    .item:hover .sub,
    .item:focus-within .sub {
      display: block;
    }
    .sub a {
      display: block;
      padding: 0.4rem 0.9rem;
      color: var(--color-text);
      text-decoration: none;
    }
    .sub a.grand {
      padding-left: 1.8rem;
      font-size: 0.9em;
    }
    .sub a:hover {
      background: color-mix(in srgb, var(--color-primary) 12%, transparent);
    }
    .content {
      flex: 1;
      width: 100%;
      max-width: 72rem;
      margin: 0 auto;
      padding: 1.5rem;
      box-sizing: border-box;
    }
    .footer {
      display: flex;
      flex-wrap: wrap;
      gap: 2rem;
      padding: 1.5rem;
      background: var(--color-secondary);
      color: var(--color-on-secondary);
    }
    .footer a {
      color: inherit;
    }
    .note {
      flex-basis: 100%;
      margin: 0;
      opacity: 0.85;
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
