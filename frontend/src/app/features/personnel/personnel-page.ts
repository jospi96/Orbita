import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { AgreementsSection } from './sections/agreements-section';
import { AttendanceSection } from './sections/attendance-section';
import { CostSettingsSection } from './sections/cost-settings-section';
import { EmployeesSection } from './sections/employees-section';
import { LeaveAccountsSection } from './sections/leave-accounts-section';

type Tab = 'persone' | 'ferie' | 'presenze' | 'contratti' | 'costo';

/** Gestione personale: persone, contratti nazionali e parametri del costo del lavoro. */
@Component({
  selector: 'app-personnel-page',
  imports: [
    EmployeesSection,
    LeaveAccountsSection,
    AttendanceSection,
    AgreementsSection,
    CostSettingsSection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <div class="page-header">
        <h1>Gestione personale</h1>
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
        @case ('persone') {
          <app-employees-section [salaries]="salaries()" />
        }
        @case ('ferie') {
          <app-leave-accounts-section />
        }
        @case ('presenze') {
          <app-attendance-section />
        }
        @case ('contratti') {
          <app-agreements-section />
        }
        @case ('costo') {
          <app-cost-settings-section />
        }
      }
    </section>
  `,
})
export class PersonnelPage {
  private readonly session = inject(AuthSession);

  /** Stipendi, contratti nazionali e costi hanno un permesso a parte. */
  protected readonly salaries = computed(() => this.session.can('SALARIES_MANAGE'));
  protected readonly tab = signal<Tab>('persone');
  protected readonly tabs = computed<readonly { id: Tab; label: string }[]>(() => [
    { id: 'persone', label: 'Persone' },
    { id: 'ferie', label: 'Ferie e calendario' },
    { id: 'presenze', label: 'Presenze' },
    ...(this.salaries()
      ? ([
          { id: 'contratti', label: 'Contratti nazionali' },
          { id: 'costo', label: 'Costo del lavoro' },
        ] as const)
      : []),
  ]);
}
