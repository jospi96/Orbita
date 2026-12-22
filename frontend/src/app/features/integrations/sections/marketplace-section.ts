import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ChannelResponse, StorefrontResponse } from '@core/api/generated/models';
import { MarketplaceService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime } from '@shared/util/format';
import { ChannelActivity } from './channel-activity';
import { ChannelCredentials } from './channel-credentials';
import { ChannelSetup } from './channel-setup';

type Panel = 'setup' | 'credentials' | 'activity';

/** Canali esterni su cui vendere o farsi trovare, ognuno con il suo stato. */
@Component({
  selector: 'app-marketplace-section',
  imports: [RouterLink, Alert, ChannelActivity, ChannelCredentials, ChannelSetup],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @for (c of channels(); track c.code) {
        <article class="card stack">
          <div class="head">
            <div>
              <h2>{{ c.name }}</h2>
              <p class="muted">{{ c.description }}</p>
            </div>
            <span class="badge" [class.badge--success]="c.enabled">{{
              c.enabled ? 'Attivo' : 'Non attivo'
            }}</span>
          </div>
          @if (c.enabled && !c.setup) {
            <p>Scegli quali prodotti pubblicare per cominciare.</p>
          }
          @if (c.enabled && c.setup) {
            @if (c.kind === 'FEED') {
              <label class="field"
                >Indirizzo da incollare in {{ c.name }}
                <input
                  readonly
                  [value]="c.feedUrl"
                  (focus)="select($event)"
                  [attr.aria-describedby]="'read-' + c.code"
                />
              </label>
              <p class="muted" [id]="'read-' + c.code">
                {{
                  c.feedReadAt
                    ? 'Letto l’ultima volta ' + dateTime(c.feedReadAt)
                    : 'Non ancora letto. Chi conosce questo indirizzo vede il catalogo: se serve puoi cambiarlo.'
                }}
              </p>
            } @else {
              <p>
                <strong>{{ c.published }}</strong> articoli pubblicati
                @if (c.errors) {
                  ·
                  <span class="badge badge--danger"
                    >{{ c.errors }} {{ c.errors === 1 ? 'rifiutato' : 'rifiutati' }}</span
                  >
                }
                @if (c.ordersToComplete) {
                  ·
                  <span class="badge badge--warning"
                    >{{ c.ordersToComplete }}
                    {{ c.ordersToComplete === 1 ? 'ordine' : 'ordini' }} da completare</span
                  >
                }
                @if (seesOrders) {
                  ·
                  <a routerLink="/ecommerce/negozio" [queryParams]="{ marketplace: c.code }"
                    >Ordini di {{ c.name }}</a
                  >
                }
                <span class="muted">
                  ·
                  {{
                    c.syncRequested
                      ? 'Allineamento in arrivo'
                      : c.lastSyncAt
                        ? 'Allineato ' + dateTime(c.lastSyncAt)
                        : 'Mai allineato'
                  }}
                </span>
              </p>
              @if (c.lastError) {
                <app-alert>{{ c.lastError }}</app-alert>
              }
            }
          }
          <div class="actions">
            <button
              class="btn btn--small"
              [class.btn--primary]="!c.enabled"
              [class.btn--ghost]="c.enabled"
              type="button"
              [attr.aria-expanded]="isOpen(c, 'credentials')"
              (click)="toggle(c, 'credentials')"
            >
              {{ c.enabled ? 'Collegamento' : 'Collega' }}
            </button>
            @if (c.enabled) {
              <button
                class="btn btn--small"
                [class.btn--primary]="!c.setup"
                [class.btn--ghost]="c.setup"
                type="button"
                [disabled]="!storefronts().length"
                [attr.aria-expanded]="isOpen(c, 'setup')"
                (click)="toggle(c, 'setup')"
              >
                Prodotti da pubblicare
              </button>
              @if (c.setup && c.kind === 'LISTINGS') {
                <button
                  class="btn btn--ghost btn--small"
                  type="button"
                  [attr.aria-expanded]="isOpen(c, 'activity')"
                  (click)="toggle(c, 'activity')"
                >
                  Articoli
                </button>
                <button
                  class="btn btn--ghost btn--small"
                  type="button"
                  [disabled]="c.syncRequested"
                  (click)="sync(c)"
                >
                  Allinea adesso
                </button>
              }
              @if (c.setup && c.kind === 'FEED') {
                <button class="btn btn--ghost btn--small" type="button" (click)="changeUrl(c)">
                  Cambia indirizzo
                </button>
              }
            }
          </div>
          @if (isOpen(c, 'credentials')) {
            <app-channel-credentials [code]="c.code" (saved)="saved()" />
          }
          @if (isOpen(c, 'setup')) {
            <app-channel-setup
              [channel]="c"
              [storefronts]="storefronts()"
              (saved)="saved()"
              (cancelled)="panel.set(null)"
            />
          }
          @if (isOpen(c, 'activity')) {
            <app-channel-activity [code]="c.code" />
          }
        </article>
      }
    </div>
  `,
  styles: `
    .head {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
    }
    p {
      margin: 0;
    }
  `,
})
export class MarketplaceSection implements OnInit {
  private readonly api = inject(MarketplaceService);
  protected readonly seesOrders = inject(AuthSession).can('ORDERS_MANAGE');

  protected readonly dateTime = formatDateTime;
  protected readonly channels = signal<ChannelResponse[]>([]);
  protected readonly storefronts = signal<StorefrontResponse[]>([]);
  /** Pannello aperto, es. "MARKETPLACE_EBAY/setup": uno alla volta. */
  protected readonly panel = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.load();
    this.api.marketplaceStorefronts().subscribe({
      next: (list) => this.storefronts.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected isOpen(channel: ChannelResponse, panel: Panel): boolean {
    return this.panel() === `${channel.code}/${panel}`;
  }

  protected toggle(channel: ChannelResponse, panel: Panel): void {
    this.panel.set(this.isOpen(channel, panel) ? null : `${channel.code}/${panel}`);
  }

  protected select(event: FocusEvent): void {
    (event.target as HTMLInputElement).select();
  }

  protected saved(): void {
    this.panel.set(null);
    this.load();
  }

  protected sync(channel: ChannelResponse): void {
    this.api.marketplaceSyncChannel({ code: channel.code }).subscribe({
      next: (updated) => this.replace(updated),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected changeUrl(channel: ChannelResponse): void {
    this.api.marketplaceChangeFeedUrl({ code: channel.code }).subscribe({
      next: (updated) => this.replace(updated),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private replace(updated: ChannelResponse): void {
    this.channels.update((list) => list.map((c) => (c.code === updated.code ? updated : c)));
  }

  private load(): void {
    this.error.set(null);
    this.api.marketplaceChannels().subscribe({
      next: (channels) => this.channels.set(channels),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
