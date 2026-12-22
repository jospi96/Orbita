import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { ActivitySection } from './sections/activity-section';
import { AppearanceSection } from './sections/appearance-section';
import { ParametersSection } from './sections/parameters-section';
import { PlatformUsersSection } from './sections/platform-users-section';
import { SectorsSection } from './sections/sectors-section';
import { TenantsSection } from './sections/tenants-section';

type Tab = 'aspetto' | 'saloni' | 'utenti' | 'settori' | 'parametri' | 'attivita';

/** Impostazioni della piattaforma (solo super admin). */
@Component({
  selector: 'app-settings-page',
  imports: [
    AppearanceSection,
    TenantsSection,
    PlatformUsersSection,
    SectorsSection,
    ParametersSection,
    ActivitySection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <div class="page-header">
        <h1>Impostazioni</h1>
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
        @case ('aspetto') {
          <app-appearance-section />
        }
        @case ('saloni') {
          <app-tenants-section />
        }
        @case ('utenti') {
          <app-platform-users-section />
        }
        @case ('settori') {
          <app-sectors-section />
        }
        @case ('parametri') {
          <app-parameters-section />
        }
        @case ('attivita') {
          <app-activity-section />
        }
      }
    </section>
  `,
})
export class SettingsPage {
  protected readonly tab = signal<Tab>('aspetto');
  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'aspetto', label: 'Aspetto' },
    { id: 'saloni', label: 'Saloni' },
    { id: 'utenti', label: 'Utenti' },
    { id: 'settori', label: 'Template di settore' },
    { id: 'parametri', label: 'Parametri globali' },
    { id: 'attivita', label: 'Registro attività' },
  ];
}
