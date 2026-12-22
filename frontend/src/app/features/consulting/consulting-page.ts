import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { ClientsSection } from './sections/clients-section';
import { ConsultingSettingsSection } from './sections/consulting-settings-section';
import { OffersSection } from './sections/offers-section';
import { ProjectsSection } from './sections/projects-section';

type Tab = 'offerte' | 'commesse' | 'clienti' | 'impostazioni';

/** Consulenza: offerte ai clienti, commesse e aziende clienti. */
@Component({
  selector: 'app-consulting-page',
  imports: [OffersSection, ProjectsSection, ClientsSection, ConsultingSettingsSection],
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
        @case ('impostazioni') {
          <app-consulting-settings-section />
        }
      }
    </section>
  `,
})
export class ConsultingPage {
  protected readonly tab = signal<Tab>('offerte');
  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'offerte', label: 'Offerte' },
    { id: 'commesse', label: 'Commesse' },
    { id: 'clienti', label: 'Clienti' },
    ...(inject(AuthSession).can('CONSULTING_MANAGE')
      ? [{ id: 'impostazioni', label: 'Impostazioni' } as const]
      : []),
  ];
}
