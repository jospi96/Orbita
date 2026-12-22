import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AuthSession } from '@core/auth/auth-session';
import { Permission } from '@core/auth/auth.models';
import { LocationsSection } from './sections/locations-section';
import { ServicesSection } from './sections/services-section';
import { SkillsSection } from './sections/skills-section';
import { StaffSection } from './sections/staff-section';

type Tab = 'servizi' | 'competenze' | 'staff' | 'sedi';

/** Amministrazione del salone: catalogo, competenze, staff, sedi e orari. */
@Component({
  selector: 'app-salon-admin-page',
  imports: [ServicesSection, SkillsSection, StaffSection, LocationsSection],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <div class="page-header">
        <h1>Gestione salone</h1>
      </div>
      <div class="tabs" role="tablist">
        @for (t of tabs(); track t.id) {
          <button
            type="button"
            role="tab"
            [attr.aria-selected]="tab() === t.id"
            (click)="tab.set(t.id)"
          >
            {{ t.label }}
          </button>
        }
      </div>
      @switch (tab()) {
        @case ('servizi') {
          <app-services-section />
        }
        @case ('competenze') {
          <app-skills-section />
        }
        @case ('staff') {
          <app-staff-section />
        }
        @case ('sedi') {
          <app-locations-section />
        }
      }
    </section>
  `,
})
export class SalonAdminPage {
  private readonly session = inject(AuthSession);
  private readonly allTabs: readonly { id: Tab; label: string; permission: Permission }[] = [
    { id: 'servizi', label: 'Servizi', permission: 'CATALOG_CONFIGURE' },
    { id: 'competenze', label: 'Categorie e competenze', permission: 'CATALOG_CONFIGURE' },
    { id: 'staff', label: 'Staff', permission: 'STAFF_MANAGE' },
    { id: 'sedi', label: 'Sedi e orari', permission: 'LOCATIONS_CONFIGURE' },
  ];

  protected readonly tabs = computed(() =>
    this.allTabs.filter((t) => this.session.can(t.permission)),
  );
  /** Una pagina può aprire direttamente una scheda, per esempio `?scheda=sedi`. */
  private readonly requested = inject(ActivatedRoute).snapshot.queryParamMap.get('scheda');
  protected readonly tab = signal<Tab>(
    (this.tabs().find((t) => t.id === this.requested) ?? this.tabs()[0])?.id ?? 'servizi',
  );
}
