import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  model,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DataTable } from '@core/api/generated/models';
import { ReportService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { DataTableView } from '@shared/components/data-table/data-table';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { Period, PeriodFilter } from './period-filter';
import { Granularity, REPORT_GROUPS, REPORT_OPTIONS, ReportType } from './report-options';

/** Un report come tabella, con l'esportazione in Excel e CSV. */
@Component({
  selector: 'app-tables-section',
  imports: [FormsModule, Alert, DataTableView, PeriodFilter],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="row filters">
        <label class="field"
          >Report
          <select [ngModel]="type()" (ngModelChange)="choose($event)">
            @for (g of groups; track g.label) {
              <optgroup [label]="g.label">
                @for (r of g.reports; track r.type) {
                  <option [value]="r.type">{{ r.label }}</option>
                }
              </optgroup>
            }
          </select>
        </label>
        @if (option().scope === 'period') {
          <app-period-filter [(period)]="period" />
        }
        @if (type() === 'SALES_BY_PERIOD') {
          <label class="field"
            >Una riga per
            <select [(ngModel)]="granularity">
              <option value="">Automatico</option>
              <option value="DAY">Giorno</option>
              <option value="WEEK">Settimana</option>
              <option value="MONTH">Mese</option>
            </select>
          </label>
        }
        @if (option().days; as d) {
          <label class="field"
            >{{ d.label }}
            <input
              type="number"
              min="1"
              max="3650"
              [ngModel]="days()"
              (change)="setDays($any($event.target).value)"
            />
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
export class TablesSection {
  private readonly api = inject(ReportService);
  private readonly downloads = inject(Downloads);

  readonly type = model.required<ReportType>();
  readonly period = model.required<Period>();

  protected readonly groups = REPORT_GROUPS;
  protected readonly granularity = signal<Granularity | ''>('');
  private readonly chosenDays = signal<number | null>(null);
  protected readonly table = signal<DataTable | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly option = computed(() => REPORT_OPTIONS.find((r) => r.type === this.type())!);
  protected readonly days = computed(() => this.chosenDays() ?? this.option().days?.value ?? null);

  /** Solo i parametri che servono al report scelto. */
  private readonly query = computed(() => {
    const scope = this.option().scope;
    const granularity = this.granularity();
    return {
      ...(scope === 'period' ? this.period() : {}),
      ...(this.type() === 'SALES_BY_PERIOD' && granularity ? { granularity } : {}),
      ...(scope === 'days' ? { days: this.days()! } : {}),
    };
  });

  constructor() {
    effect((onCleanup) => {
      const request = this.api.reportTable({ type: this.type(), ...this.query() }).subscribe({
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

  protected choose(type: ReportType): void {
    this.chosenDays.set(null);
    this.type.set(type);
  }

  protected setDays(value: string): void {
    const days = Math.round(Number(value));
    this.chosenDays.set(days >= 1 ? days : null);
  }

  protected save(format: 'XLSX' | 'CSV'): void {
    this.error.set(null);
    const params: Record<string, string> = { format };
    for (const [name, value] of Object.entries(this.query())) {
      params[name] = String(value);
    }
    this.downloads
      .save(ReportService.ReportExportPath.replace('{type}', this.type()), params)
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }
}
