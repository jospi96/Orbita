import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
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
  CATALOG_PERMISSIONS,
  CONSULTING_PERMISSIONS,
  PERSONNEL_PERMISSIONS,
  SHOP_PERMISSIONS,
  billsServicesOnly,
  canManageSalon,
  worksOnSales,
} from '@core/auth/home-path';
import { ThemeService } from '@core/theme/theme.service';
import { LayoutRouteData } from '@layout/layout-route-data';
import { CompanyOutlet } from '@layout/company-outlet';
import { TenantSwitcher } from '@shared/components/tenant-switcher/tenant-switcher';
import { Icon, IconName } from '@shared/ui/icon/icon';

interface NavLink {
  path: string;
  label: string;
  icon: IconName;
  allowed: boolean;
}

/**
 * Template "Professionale": lo staff lavora con un menu laterale fisso (a scomparsa su telefono),
 * chi non ha fatto l'accesso vede solo una barra essenziale in alto.
 */
@Component({
  selector: 'app-professionale-layout',
  imports: [NgTemplateOutlet, CompanyOutlet, RouterLink, RouterLinkActive, TenantSwitcher, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(document:keydown.escape)': 'menuOpen.set(false)' },
  templateUrl: './professionale-layout.html',
  styleUrl: './professionale-layout.scss',
})
export class ProfessionaleLayout {
  protected readonly session = inject(AuthSession);
  protected readonly theme = inject(ThemeService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly menuOpen = signal(false);

  /** Voci del menu per area: solo quelle che l'utente puo' aprire. */
  protected readonly groups = computed(() => {
    const session = this.session;
    const agenda = session.superAdmin() || session.canAny(AGENDA_PERMISSIONS);
    const servicesOnly = billsServicesOnly(session);
    const groups: { label: string; links: NavLink[] }[] = [
      {
        label: '',
        links: [
          { path: '/agenda', label: 'Agenda', icon: 'calendar', allowed: agenda },
          { path: '/prenota', label: 'Prenota', icon: 'calendar-plus', allowed: agenda },
        ],
      },
      {
        label: worksOnSales(session) && !servicesOnly ? 'E-commerce' : 'Catalogo e magazzino',
        links: [
          {
            path: '/ecommerce/negozio',
            label: 'Negozio online',
            icon: 'store',
            allowed: session.canAny(SHOP_PERMISSIONS),
          },
          {
            path: '/ecommerce/catalogo',
            label: 'Catalogo',
            icon: 'tag',
            allowed: session.canAny(CATALOG_PERMISSIONS),
          },
          {
            path: '/ecommerce/fatturazione',
            label: 'Fatturazione',
            icon: 'receipt',
            allowed: session.can('INVOICES_READ') && !servicesOnly,
          },
          {
            path: '/magazzino',
            label: 'Magazzino',
            icon: 'box',
            allowed: session.can('INVENTORY_MANAGE'),
          },
          {
            path: '/ecommerce/marketing',
            label: 'Marketing',
            icon: 'megaphone',
            allowed: session.can('MARKETING_MANAGE'),
          },
          {
            path: '/ecommerce/integrazioni',
            label: 'Integrazioni',
            icon: 'plug',
            allowed: session.can('INTEGRATIONS_MANAGE'),
          },
          {
            path: '/ecommerce/report',
            label: 'Report',
            icon: 'chart',
            allowed: session.can('REPORTS_VIEW'),
          },
        ],
      },
      {
        label: 'Consulenza',
        links: [
          {
            path: '/consulenza',
            label:
              session.can('CONSULTING_MANAGE') || session.can('CONSULTING_LEAD')
                ? 'Offerte e commesse'
                : 'Proposte di fattura',
            icon: 'briefcase',
            allowed: session.canAny(CONSULTING_PERMISSIONS),
          },
          {
            path: '/ecommerce/fatturazione',
            label: 'Fatturazione',
            icon: 'receipt',
            allowed: servicesOnly,
          },
        ],
      },
      {
        label: 'Personale',
        links: [
          {
            path: '/area',
            label: 'Area personale',
            icon: 'user',
            allowed: session.canAny(AREA_PERMISSIONS),
          },
          {
            path: '/approvazioni',
            label: 'Approvazioni',
            icon: 'check',
            allowed: session.canAny(APPROVAL_PERMISSIONS),
          },
          {
            path: '/dotazioni',
            label: 'Dotazioni',
            icon: 'laptop',
            allowed: session.can('EQUIPMENT_MANAGE'),
          },
          {
            path: '/personale',
            label: 'Gestione personale',
            icon: 'badge',
            allowed: session.canAny(PERSONNEL_PERMISSIONS),
          },
          {
            path: '/cedolini',
            label: 'Cedolini',
            icon: 'receipt',
            allowed: session.can('PAYROLL_MANAGE'),
          },
        ],
      },
      {
        label: 'Clienti',
        links: [
          {
            path: '/assistenza',
            label: 'Assistenza',
            icon: 'support',
            allowed: session.can('SUPPORT_MANAGE'),
          },
        ],
      },
      {
        label: 'Amministrazione',
        links: [
          {
            path: '/gestione',
            label: 'Gestione',
            icon: 'scissors',
            allowed: canManageSalon(session),
          },
          {
            path: '/utenti',
            label: 'Utenti e profili',
            icon: 'users',
            allowed: session.can('USERS_MANAGE'),
          },
          {
            path: '/impostazioni',
            label: 'Impostazioni',
            icon: 'sliders',
            allowed: session.superAdmin(),
          },
        ],
      },
    ];
    return groups
      .map((g) => ({ ...g, links: g.links.filter((l) => l.allowed) }))
      .filter((g) => g.links.length > 0);
  });

  private readonly navigationEnd = this.router.events.pipe(
    filter((event) => event instanceof NavigationEnd),
  );

  /** Copertina visibile se la rotta foglia la chiede. */
  protected readonly showCover = toSignal(
    this.navigationEnd.pipe(
      // Il layout arriva in lazy loading, spesso a navigazione gia' finita: si legge subito la rotta.
      startWith(null),
      map(() => this.leafData().cover === true),
    ),
    { initialValue: false },
  );

  constructor() {
    this.navigationEnd.pipe(takeUntilDestroyed()).subscribe(() => this.menuOpen.set(false));
  }

  protected initials(name: string): string {
    const words = name.split(/\s+/).filter(Boolean);
    return words
      .slice(0, 2)
      .map((w) => w[0].toUpperCase())
      .join('');
  }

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
