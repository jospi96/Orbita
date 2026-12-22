import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { ClientsSection } from './sections/clients-section';
import { ConsultingSettingsSection } from './sections/consulting-settings-section';
import { InvoicingSection } from './sections/invoicing-section';
import { OffersSection } from './sections/offers-section';
import { ProjectsSection } from './sections/projects-section';
import { ConsultingReportsSection } from './sections/reports-section';

type Tab = 'offerte' | 'commesse' | 'clienti' | 'fatture' | 'report' | 'impostazioni';

/** Consulenza: offerte ai clienti, commesse, aziende clienti e fatture dalle ore. */
@Component({
  selector: 'app-consulting-page',
  imports: [
    OffersSection,
    ProjectsSection,
    ClientsSection,
    InvoicingSection,
    ConsultingReportsSection,
    ConsultingSettingsSection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <div class="page-header">
        <h1>Consulenza</h1>
      </div>
      <div class="tabs" role="tablist">
        @for (t of tabs; track t.id) {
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
        @case ('offerte') {
          <app-offers-section (openProjects)="tab.set('commesse')" />
        }
        @case ('commesse') {
          <app-projects-section />
        }
        @case ('clienti') {
          <app-clients-section />
        }
        @case ('fatture') {
          <app-invoicing-section />
        }
        @case ('report') {
          <app-consulting-reports-section />
        }
        @case ('impostazioni') {
          <app-consulting-settings-section />
        }
      }
    </section>
  `,
})
export class ConsultingPage {
  private readonly session = inject(AuthSession);

  protected readonly tabs = this.allowedTabs();
  protected readonly tab = signal<Tab>(this.tabs[0].id);

  /** Il contabile vede solo le fatture; il responsabile di commessa tutto il resto. */
  private allowedTabs(): { id: Tab; label: string }[] {
    const manage = this.session.can('CONSULTING_MANAGE');
    const projects = manage || this.session.can('CONSULTING_LEAD');
    const all: { id: Tab; label: string; allowed: boolean }[] = [
      { id: 'offerte', label: 'Offerte', allowed: projects },
      { id: 'commesse', label: 'Commesse', allowed: projects },
      { id: 'clienti', label: 'Clienti', allowed: projects },
      { id: 'fatture', label: 'Fatture', allowed: this.session.can('CONSULTING_BILLING') },
      { id: 'report', label: 'Report', allowed: projects },
      { id: 'impostazioni', label: 'Impostazioni', allowed: manage },
    ];
    return all.filter((t) => t.allowed);
  }
}
