import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import {
  ActivatedRoute,
  ActivatedRouteSnapshot,
  ResolveEnd,
  Router,
  RouterOutlet,
} from '@angular/router';
import { filter, map } from 'rxjs';
import { AuthSession } from '@core/auth/auth-session';
import { TenantStore } from '@core/tenant/tenant.store';
import { TenantSwitcher } from '@shared/components/tenant-switcher/tenant-switcher';
import { LayoutRouteData } from './layout-route-data';

/**
 * Contenuto delle pagine per i layout. Il super admin lavora su un'azienda alla volta: finche' non la
 * sceglie, al posto delle pagine operative trova la scelta; quando la cambia, la pagina riparte da
 * capo con i dati della nuova azienda.
 */
@Component({
  selector: 'app-company-outlet',
  imports: [RouterOutlet, TenantSwitcher],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (needsCompany()) {
      <section class="page page--narrow">
        <h1>Scegli un'azienda</h1>
        <div class="card stack">
          <p>
            Questa pagina mostra i dati di una sola azienda. Scegli quella su cui lavorare: puoi
            cambiarla quando vuoi dal menu.
          </p>
          <app-tenant-switcher />
        </div>
      </section>
    } @else {
      @for (company of [workingOn()]; track company) {
        <router-outlet />
      }
    }
  `,
  styles: `
    :host {
      display: contents;
    }
  `,
})
export class CompanyOutlet {
  private readonly session = inject(AuthSession);
  private readonly tenants = inject(TenantStore);
  private readonly route = inject(ActivatedRoute);

  /**
   * Pagine che non riguardano una sola azienda (impostazioni, account, accesso). Si decide prima che
   * la pagina nuova venga creata, altrimenti farebbe in tempo a chiedere dati senza un'azienda.
   */
  private readonly platformPage = toSignal(
    inject(Router).events.pipe(
      filter((event) => event instanceof ResolveEnd),
      map((event) => isPlatformPage(event.state.root)),
    ),
    // Il layout arriva in lazy loading, spesso a navigazione gia' finita: si legge subito la rotta.
    { initialValue: isPlatformPage(this.route.snapshot) },
  );

  protected readonly needsCompany = computed(
    () => this.session.superAdmin() && !this.tenants.tenantId() && !this.platformPage(),
  );
  protected readonly workingOn = computed(() =>
    this.session.superAdmin() && !this.platformPage() ? this.tenants.tenantId() : null,
  );
}

function isPlatformPage(route: ActivatedRouteSnapshot): boolean {
  let current = route;
  while (current.firstChild) {
    current = current.firstChild;
  }
  return (current.data as LayoutRouteData).platform === true;
}
