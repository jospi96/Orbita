import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import {
  ActivatedRoute,
  NavigationEnd,
  Router,
  RouterLink,
  RouterLinkActive,
} from '@angular/router';
import { filter, map, startWith } from 'rxjs';
import { AuthSession } from '@core/auth/auth-session';
import {
  AGENDA_PERMISSIONS,
  APPROVAL_PERMISSIONS,
  AREA_PERMISSIONS,
  CONSULTING_PERMISSIONS,
  ECOMMERCE_PERMISSIONS,
  billsServicesOnly,
  canManageSalon as salonAdminAllowed,
  worksOnSales,
} from '@core/auth/home-path';
import { ThemeService } from '@core/theme/theme.service';
import { LayoutRouteData } from '@layout/layout-route-data';
import { CompanyOutlet } from '@layout/company-outlet';
import { TenantSwitcher } from '@shared/components/tenant-switcher/tenant-switcher';

/**
 * Template "Classico": barra in alto con logo e navigazione, contenuti centrati su schede.
 * Le pagine non sanno di essere qui dentro: un altro template sostituisce solo questa cartella.
 */
@Component({
  selector: 'app-classico-layout',
  imports: [CompanyOutlet, RouterLink, RouterLinkActive, TenantSwitcher],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './classico-layout.html',
  styleUrl: './classico-layout.scss',
})
export class ClassicoLayout {
  protected readonly session = inject(AuthSession);
  protected readonly theme = inject(ThemeService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  /** Catalogo e negozio online stanno insieme sotto "E-commerce". */
  protected readonly ecommercePermissions = ECOMMERCE_PERMISSIONS;
  protected readonly areaPermissions = AREA_PERMISSIONS;
  protected readonly approvalPermissions = APPROVAL_PERMISSIONS;
  /** Senza negozio il catalogo serve solo a descrivere le dotazioni. */
  protected readonly sales = () => worksOnSales(this.session);
  protected readonly consultingPermissions = CONSULTING_PERMISSIONS;
  /** Chi fattura solo consulenza non ha una sezione E-commerce: gli basta la fatturazione. */
  protected readonly servicesOnly = () => billsServicesOnly(this.session);
  /** Agenda e prenotazione servono solo alle aziende con il modulo Agenda (non a un negozio). */
  protected readonly hasAgenda = () =>
    this.session.superAdmin() || this.session.canAny(AGENDA_PERMISSIONS);
  /** Servizi, staff e orari della sede: pagina del salone, nascosta a chi non ha l'agenda. */
  protected readonly canManageSalon = () => salonAdminAllowed(this.session);

  /** Copertina visibile se la rotta foglia la chiede. */
  protected readonly showCover = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      // Il layout arriva in lazy loading, spesso a navigazione gia' finita: si legge subito la rotta.
      startWith(null),
      map(() => this.leafData().cover === true),
    ),
    { initialValue: false },
  );

  protected logout(): void {
    this.session.logout();
    void this.router.navigate(['/prenota']);
  }

  private leafData(): LayoutRouteData {
    let current = this.route.snapshot;
    while (current.firstChild) {
      current = current.firstChild;
    }
    return current.data as LayoutRouteData;
  }
}
