import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { Permission } from '@core/auth/auth.models';
import { HoursSection } from './sections/hours-section';
import { ServicesSection } from './sections/services-section';
import { SkillsSection } from './sections/skills-section';
import { StaffSection } from './sections/staff-section';

type Tab = 'servizi' | 'competenze' | 'staff' | 'orari';

/** Amministrazione del salone: catalogo, competenze, staff e orari delle sedi. */
@Component({
  selector: 'app-salon-admin-page',
  imports: [ServicesSection, SkillsSection, StaffSection, HoursSection],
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
        @case ('orari') {
          <app-hours-section />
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
    { id: 'orari', label: 'Orari della sede', permission: 'LOCATIONS_CONFIGURE' },
  ];

  protected readonly tabs = computed(() =>
    this.allTabs.filter((t) => this.session.can(t.permission)),
  );
  protected readonly tab = signal<Tab>(this.tabs()[0]?.id ?? 'servizi');
}
