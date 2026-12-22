import { Injectable, computed, inject, signal } from '@angular/core';
import { ShopCart, ShopPrice, ShopStorefrontResponse } from '@core/api/generated/models';
import { NegozioOnlineService } from '@core/api/generated/services';
import { problemCode, problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { Observable, of, switchMap, tap } from 'rxjs';
import {
  SHOP_PAYMENTS_EN,
  SHOP_PROBLEMS_EN,
  SHOP_PROBLEM_EN,
  SHOP_TEXTS_EN,
  ShopText,
} from './shop-texts';

const LANGUAGE_KEY = 'orbita.shop.language';
const CURRENCY_KEY = 'orbita.shop.currency';
const CART_KEY = 'orbita.shop.cart';
const CODE_KEY = 'orbita.shop.code';

/**
 * Stato del negozio online: insegna del dominio, lingua e valuta scelte dal cliente e carrello.
 * Il carrello dell'ospite si ritrova con il token salvato nel browser (valido 60 giorni).
 */
@Injectable({ providedIn: 'root' })
export class ShopState {
  private readonly api = inject(NegozioOnlineService);
  private readonly tenants = inject(TenantStore);

  readonly storefront = signal<ShopStorefrontResponse | null>(null);
  readonly cart = signal<ShopCart | null>(null);
  readonly error = signal<string | null>(null);
  readonly language = signal<string | null>(localStorage.getItem(LANGUAGE_KEY));
  readonly currency = signal<string | null>(localStorage.getItem(CURRENCY_KEY));
  readonly cartCount = computed(() => this.cart()?.itemCount ?? 0);
  /** Percorso del negozio nell'applicazione, senza barra finale. */
  readonly base = '/shop';

  /** Carica l'insegna (menu e testi nella lingua scelta) e poi il carrello salvato. */
  load(): void {
    this.api
      .publicShopStorefront({
        language: this.language() ?? undefined,
        currency: this.currency() ?? undefined,
      })
      .subscribe({
        next: (storefront) => {
          this.error.set(null);
          this.storefront.set(storefront);
          this.remember(storefront.language, storefront.currency);
          // Tema e immagini dell'azienda: come per la prenotazione, si leggono con il suo tenant.
          this.tenants.set(storefront.tenantId);
          this.loadCart();
        },
        error: (e: unknown) => this.error.set(this.problem(e)),
      });
  }

  setLanguage(language: string): void {
    this.remember(language, this.currency());
    this.load();
  }

  setCurrency(currency: string): void {
    this.remember(this.language(), currency);
    this.load();
  }

  /** Aggiunge (o toglie, con quantita' 0) una variante; crea il carrello alla prima aggiunta. */
  setLine(variantId: string, quantity: number): Observable<ShopCart> {
    return this.ensureCart().pipe(
      switchMap((cart) =>
        this.api.publicShopSetLine({ token: cart.token, variantId, body: { quantity } }),
      ),
      tap((cart) => this.cart.set(cart)),
    );
  }

  /** Rilegge il carrello dal server, es. dopo un ordine che lo ha svuotato. */
  reloadCart(): void {
    this.loadCart();
  }

  /** Passa a un altro carrello, es. quello dell'account appena entrato. */
  useCart(token: string): void {
    localStorage.setItem(CART_KEY, token);
    this.loadCart();
  }

  /** Codice sconto arrivato con un link: il checkout lo applica da solo in questa visita. */
  rememberCode(code: string | null): void {
    if (code) {
      sessionStorage.setItem(CODE_KEY, code);
    }
  }

  savedCode(): string | null {
    return sessionStorage.getItem(CODE_KEY);
  }

  /** Dopo l'uscita dall'account si riparte con un carrello vuoto. */
  forgetCart(): void {
    localStorage.removeItem(CART_KEY);
    this.cart.set(null);
  }

  /** Testo fisso del negozio nella lingua scelta; `{0}`, `{1}`... sono i valori da inserire. */
  t(text: ShopText, ...values: (string | number | null | undefined)[]): string {
    const translated = this.italian() ? text : SHOP_TEXTS_EN[text];
    return translated.replace(/\{(\d)\}/g, (_, i: string) => String(values[Number(i)] ?? ''));
  }

  /** Errore da mostrare al cliente: il server li scrive in italiano, i piu' comuni si traducono. */
  problem(error: unknown): string {
    if (this.italian()) {
      return problemMessage(error);
    }
    return SHOP_PROBLEMS_EN[problemCode(error) ?? ''] ?? SHOP_PROBLEM_EN;
  }

  paymentName(code: string, name: string): string {
    return (this.italian() ? null : SHOP_PAYMENTS_EN[code]?.name) ?? name;
  }

  paymentDescription(code: string, description: string): string {
    return (this.italian() ? null : SHOP_PAYMENTS_EN[code]?.description) ?? description;
  }

  private italian(): boolean {
    return (this.language() ?? 'it') === 'it';
  }

  /** "12,90 €" nella lingua del negozio. */
  format(price: ShopPrice): string {
    return new Intl.NumberFormat(this.language() ?? 'it', {
      style: 'currency',
      currency: price.currency,
      useGrouping: true,
    }).format(price.amount);
  }

  /** Data e ora nella lingua del negozio, es. "22 dic 2026, 15:04"; vuoto se non c'e'. */
  moment(iso: string | null): string {
    return iso
      ? new Intl.DateTimeFormat(this.language() ?? 'it', {
          dateStyle: 'medium',
          timeStyle: 'short',
        }).format(new Date(iso))
      : '';
  }

  private remember(language: string | null, currency: string | null): void {
    this.language.set(language);
    this.currency.set(currency);
    if (language) {
      localStorage.setItem(LANGUAGE_KEY, language);
    }
    if (currency) {
      localStorage.setItem(CURRENCY_KEY, currency);
    }
  }

  private ensureCart(): Observable<ShopCart> {
    const current = this.cart();
    if (current) {
      return of(current);
    }
    return this.api
      .publicShopCreateCart({
        body: { currency: this.currency() ?? undefined, language: this.language() ?? undefined },
      })
      .pipe(
        tap((cart) => {
          localStorage.setItem(CART_KEY, cart.token);
          this.cart.set(cart);
        }),
      );
  }

  private loadCart(): void {
    const token = localStorage.getItem(CART_KEY);
    if (!token) {
      return;
    }
    this.api.publicShopCart({ token }).subscribe({
      next: (cart) => {
        // Il carrello segue lingua e valuta scelte adesso.
        if (cart.currency !== this.currency() || cart.language !== this.language()) {
          this.api
            .publicShopPreferences({
              token,
              body: {
                currency: this.currency() ?? cart.currency,
                language: this.language() ?? cart.language,
              },
            })
            .subscribe({ next: (updated) => this.cart.set(updated) });
        } else {
          this.cart.set(cart);
        }
      },
      // Scaduto o sconosciuto: si riparte con un carrello nuovo alla prossima aggiunta.
      error: () => {
        localStorage.removeItem(CART_KEY);
        this.cart.set(null);
      },
    });
  }
}
