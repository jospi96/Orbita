import { Injectable, computed, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { Observable, tap } from 'rxjs';
import {
  CustomerIdentity,
  CustomerRegisterRequest,
  CustomerSession,
} from '@core/api/generated/models';
import { AreaClienteAccountService } from '@core/api/generated/services';
import { TenantStore } from '@core/tenant/tenant.store';

/** Lo stesso del negozio online: l'account del cliente e' uno solo per azienda. */
const SESSION_KEY = 'orbita.shop.account';

/** Sceglie il salone del link (`?salone=`), se c'e'. Falso se non si sa di quale salone si parla. */
export function useSalonOfLink(route: ActivatedRoute, tenants: TenantStore): boolean {
  const salon = route.snapshot.queryParamMap.get('salone');
  if (salon) {
    tenants.set(salon);
  }
  return tenants.tenantId() !== null;
}

/** Account del cliente nelle pagine di prenotazione; non c'entra con l'accesso dello staff. */
@Injectable({ providedIn: 'root' })
export class CustomerAccountState {
  private readonly api = inject(AreaClienteAccountService);

  private readonly session = signal<string | null>(localStorage.getItem(SESSION_KEY));
  readonly token = this.session.asReadonly();
  readonly account = signal<CustomerIdentity | null>(null);
  /** Parametro con la sessione, da unire a quelli delle chiamate. */
  readonly header = computed(() => ({ 'X-Shop-Account': this.session() ?? undefined }));

  /** Rilegge l'account della sessione salvata, anche se e' iniziata nel negozio; se e' scaduta si torna ospiti. */
  restore(): void {
    this.session.set(localStorage.getItem(SESSION_KEY));
    if (!this.session()) {
      this.account.set(null);
      return;
    }
    this.api.customerAreaAccountMe(this.header()).subscribe({
      next: (account) => this.account.set(account),
      error: () => this.forget(),
    });
  }

  login(email: string, password: string): Observable<CustomerSession> {
    return this.enter(this.api.customerAreaAccountLogin({ body: { email, password } }));
  }

  register(body: CustomerRegisterRequest): Observable<CustomerSession> {
    return this.enter(this.api.customerAreaAccountRegister({ body }));
  }

  logout(): void {
    this.api.customerAreaAccountLogout(this.header()).subscribe({ error: () => undefined });
    this.forget();
  }

  forget(): void {
    localStorage.removeItem(SESSION_KEY);
    this.session.set(null);
    this.account.set(null);
  }

  private enter(request: Observable<CustomerSession>): Observable<CustomerSession> {
    return request.pipe(
      tap((session) => {
        localStorage.setItem(SESSION_KEY, session.token);
        this.session.set(session.token);
        this.account.set(session.account);
      }),
    );
  }
}
