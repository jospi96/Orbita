import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DataTable } from '@core/api/generated/models';
import { ConsulenzaReportService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { DataTableView } from '@shared/components/data-table/data-table';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { monthToClose } from '@shared/util/months';

type ReportType = 'MARGIN_BY_PROJECT' | 'MARGIN_BY_CONSULTANT' | 'UTILIZATION' | 'AVAILABILITY';

/** Report della consulenza: margini, ore fatturabili e consulenti liberi. */
@Component({
  selector: 'app-consulting-reports-section',
  imports: [FormsModule, Alert, DataTableView],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="row filters">
        <label class="field"
          >Report
          <select [(ngModel)]="type">
            @for (r of reports; track r.type) {
              <option [value]="r.type">{{ r.label }}</option>
            }
          </select>
        </label>
        @if (type() === 'AVAILABILITY') {
          <label class="field"
            >Settimane da mostrare
            <select [(ngModel)]="weeks">
              <option [ngValue]="4">4</option>
              <option [ngValue]="8">8</option>
              <option [ngValue]="13">13</option>
            </select>
          </label>
        } @else {
          <label class="field"
            >Dal mese
            <input type="month" #a [value]="from()" (change)="setMonths(a.value, to())" />
          </label>
          <label class="field"
            >Al mese
            <input type="month" #b [value]="to()" (change)="setMonths(from(), b.value)" />
          </label>
        }
        <div class="actions">
          <button class="btn btn--primary" type="button" (click)="save('XLSX')">Excel</button>
          <button class="btn btn--ghost" type="button" (click)="save('CSV')">CSV</button>
        </div>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (table(); as t) {
        <app-data-table [table]="t" [loading]="loading()" />
      }
    </div>
  `,
  styles: `
    .filters {
      align-items: end;
    }
  `,
})
export class ConsultingReportsSection {
  private readonly api = inject(ConsulenzaReportService);
  private readonly downloads = inject(Downloads);

  /** Dal costo si risale agli stipendi: senza quel permesso i margini non si propongono. */
  protected readonly reports: { type: ReportType; label: string }[] = [
    { type: 'UTILIZATION', label: 'Ore fatturabili' },
    { type: 'AVAILABILITY', label: 'Consulenti liberi' },
    ...(inject(AuthSession).can('SALARIES_MANAGE')
      ? ([
          { type: 'MARGIN_BY_PROJECT', label: 'Margini per commessa' },
          { type: 'MARGIN_BY_CONSULTANT', label: 'Margini per consulente' },
        ] as const)
      : []),
  ];
  protected readonly type = signal<ReportType>('UTILIZATION');
  protected readonly from = signal(monthToClose(new Date()));
  protected readonly to = signal(monthToClose(new Date()));
  protected readonly weeks = signal(8);
  protected readonly table = signal<DataTable | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Solo i parametri che servono al report scelto. */
  private readonly query = computed(() =>
    this.type() === 'AVAILABILITY'
      ? { weeks: this.weeks() }
      : { from: `${this.from()}-01`, to: `${this.to()}-01` },
  );

  constructor() {
    effect((onCleanup) => {
      const request = this.api
        .consultingReportTable({ type: this.type(), ...this.query() })
        .subscribe({
          next: (table) => {
            this.table.set(table);
            this.error.set(null);
            this.loading.set(false);
          },
          error: (e: unknown) => {
            this.error.set(problemMessage(e));
            this.loading.set(false);
          },
        });
      this.loading.set(!request.closed);
      onCleanup(() => request.unsubscribe());
    });
  }

  protected setMonths(from: string, to: string): void {
    if (from && to) {
      this.from.set(from);
      this.to.set(to);
    }
  }

  protected save(format: 'XLSX' | 'CSV'): void {
    this.error.set(null);
    const params: Record<string, string> = { format };
    for (const [name, value] of Object.entries(this.query())) {
      params[name] = String(value);
    }
    this.downloads
      .save(
        ConsulenzaReportService.ConsultingReportExportPath.replace('{type}', this.type()),
        params,
      )
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }
}
