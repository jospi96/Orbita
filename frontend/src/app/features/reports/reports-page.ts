import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { EcommerceNav } from '@shared/components/ecommerce-nav/ecommerce-nav';
import { Period, presetPeriod } from './sections/period-filter';
import { ReportType } from './sections/report-options';
import { CompanyActivitySection } from './sections/company-activity-section';
import { DashboardSection } from './sections/dashboard-section';
import { SchedulesSection } from './sections/schedules-section';
import { TablesSection } from './sections/tables-section';

type Tab = 'statistiche' | 'report' | 'invii' | 'attivita';

/** Statistiche con i grafici, report da esportare, invii periodici e registro attività. */
@Component({
  selector: 'app-reports-page',
  imports: [
    EcommerceNav,
    DashboardSection,
    TablesSection,
    SchedulesSection,
    CompanyActivitySection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <app-ecommerce-nav />
      <div class="page-header"><h1>Report</h1></div>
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
        @case ('statistiche') {
          <app-dashboard-section (opened)="open($event)" />
        }
        @case ('report') {
          <app-tables-section [(type)]="type" [(period)]="period" />
        }
        @case ('invii') {
          <app-schedules-section />
        }
        @case ('attivita') {
          <app-company-activity-section />
        }
      }
    </section>
  `,
})
export class ReportsPage {
  private readonly session = inject(AuthSession);

  protected readonly tab = signal<Tab>('statistiche');
  protected readonly type = signal<ReportType>('SALES_BY_PERIOD');
  protected readonly period = signal<Period>(presetPeriod('30'));
  protected readonly tabs = computed(() => {
    const all: { id: Tab; label: string; allowed: boolean }[] = [
      { id: 'statistiche', label: 'Statistiche', allowed: true },
      { id: 'report', label: 'Tabelle ed esportazioni', allowed: true },
      { id: 'invii', label: 'Invii via email', allowed: true },
      { id: 'attivita', label: 'Registro attività', allowed: this.session.can('USERS_MANAGE') },
    ];
    return all.filter((t) => t.allowed);
  });

  protected open(request: { type: ReportType; period: Period }): void {
    this.type.set(request.type);
    this.period.set(request.period);
    this.tab.set('report');
  }
}
