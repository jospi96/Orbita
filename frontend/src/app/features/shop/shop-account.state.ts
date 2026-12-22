import { Injectable, computed, inject, signal } from '@angular/core';
import {
  ShopAccountRegisterRequest,
  ShopAccountResponse,
  ShopAccountSessionResponse,
} from '@core/api/generated/models';
import { NegozioOnlineAccountService } from '@core/api/generated/services';
import { Observable, tap } from 'rxjs';
import { ShopState } from './shop.state';

const SESSION_KEY = 'orbita.shop.account';

/**
 * Account del cliente nel negozio. Il segreto della sessione resta nel browser e va nell'header
 * X-Shop-Account; non c'entra con l'accesso dello staff.
 */
@Injectable({ providedIn: 'root' })
export class ShopAccountState {
  private readonly api = inject(NegozioOnlineAccountService);
  private readonly shop = inject(ShopState);

  private readonly session = signal<string | null>(localStorage.getItem(SESSION_KEY));
  readonly account = signal<ShopAccountResponse | null>(null);
  readonly loggedIn = computed(() => this.account() !== null);
  /** Segreto della sessione, per i componenti che fanno le loro chiamate. */
  readonly token = this.session.asReadonly();
  /** Parametro con la sessione, da unire a quelli delle chiamate. */
  readonly header = computed(() => ({ 'X-Shop-Account': this.session() ?? undefined }));

  /** Rilegge l'account della sessione salvata; se e' scaduta si torna ospiti. */
  restore(): void {
    if (!this.session() || this.account()) {
      return;
    }
    this.api.shopAccountMe(this.header()).subscribe({
      next: (account) => this.account.set(account),
      error: () => this.forget(),
    });
  }

  login(email: string, password: string): Observable<ShopAccountSessionResponse> {
    return this.enter(
      this.api.shopAccountLogin({ body: { email, password, cartToken: this.cartToken() } }),
    );
  }

  register(request: ShopAccountRegisterRequest): Observable<ShopAccountSessionResponse> {
    return this.enter(
      this.api.shopAccountRegister({ body: { ...request, cartToken: this.cartToken() } }),
    );
  }

  google(credential: string): Observable<ShopAccountSessionResponse> {
    return this.enter(
      this.api.shopAccountGoogle({ body: { credential, cartToken: this.cartToken() } }),
    );
  }

  logout(): void {
    this.api.shopAccountLogout(this.header()).subscribe({ error: () => undefined });
    this.forget();
    this.shop.forgetCart();
  }

  forget(): void {
    localStorage.removeItem(SESSION_KEY);
    this.session.set(null);
    this.account.set(null);
  }

  private cartToken(): string | undefined {
    return this.shop.cart()?.token;
  }

  private enter(
    request: Observable<ShopAccountSessionResponse>,
  ): Observable<ShopAccountSessionResponse> {
    return request.pipe(
      tap((session) => {
        localStorage.setItem(SESSION_KEY, session.token);
        this.session.set(session.token);
        this.account.set(session.account);
        if (session.cartToken) {
          this.shop.useCart(session.cartToken);
        }
      }),
    );
  }
}
