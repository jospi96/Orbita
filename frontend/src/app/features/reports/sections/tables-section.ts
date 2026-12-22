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
import { ReportColumn, ReportTable } from '@core/api/generated/models';
import { ReportService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { formatDate, formatMoney } from '@shared/util/format';
import { Period, PeriodFilter } from './period-filter';
import { Granularity, REPORT_GROUPS, REPORT_OPTIONS, ReportType } from './report-options';

const DECIMAL = new Intl.NumberFormat('it', { minimumFractionDigits: 1 });
const WHOLE = new Intl.NumberFormat('it');

/** Righe mostrate a schermo: oltre conviene il file. */
const MAX_ROWS = 500;

/** Un report come tabella, con l'esportazione in Excel e CSV. */
@Component({
  selector: 'app-tables-section',
  imports: [FormsModule, Alert, PeriodFilter],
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
        <div [class.loading]="loading()" [attr.aria-busy]="loading()">
          <h2>{{ t.title }}</h2>
          <p class="muted">{{ t.subtitle }}</p>
          <div class="scroll">
            <table class="table">
              <thead>
                <tr>
                  @for (c of t.columns; track $index) {
                    <th scope="col" [class.number]="isNumber(c)">{{ c.label }}</th>
                  }
                </tr>
              </thead>
              <tbody>
                @for (r of rows(); track $index) {
                  <tr>
                    @for (cell of r; track $index) {
                      <td [class.number]="isNumber(t.columns[$index])">
                        {{ format(t.columns[$index], cell) }}
                      </td>
                    }
                  </tr>
                } @empty {
                  <tr>
                    <td class="muted" [attr.colspan]="t.columns.length">Niente da mostrare.</td>
                  </tr>
                }
              </tbody>
              @if (t.totals.length && t.rows.length) {
                <tfoot>
                  <tr>
                    @for (cell of t.totals; track $index) {
                      <td [class.number]="isNumber(t.columns[$index])">
                        <strong>{{ cell === null ? '' : format(t.columns[$index], cell) }}</strong>
                      </td>
                    }
                  </tr>
                </tfoot>
              }
            </table>
          </div>
          @if (t.rows.length > maxRows) {
            <p class="muted">
              Prime {{ maxRows }} righe su {{ t.rows.length }}: nel file ci sono tutte.
            </p>
          }
          @for (note of t.notes; track note) {
            <p class="muted note">{{ note }}</p>
          }
        </div>
      }
    </div>
  `,
  styles: `
    .filters {
      align-items: end;
    }
    .loading {
      opacity: 0.55;
    }
    .scroll {
      overflow-x: auto;
      margin: 0.75rem 0;
    }
    .number {
      text-align: right;
      font-variant-numeric: tabular-nums;
      white-space: nowrap;
    }
    p {
      margin: 0;
    }
    .note {
      font-size: 0.8125rem;
    }
  `,
})
export class TablesSection {
  private readonly api = inject(ReportService);
  private readonly downloads = inject(Downloads);

  readonly type = model.required<ReportType>();
  readonly period = model.required<Period>();

  protected readonly groups = REPORT_GROUPS;
  protected readonly maxRows = MAX_ROWS;
  protected readonly granularity = signal<Granularity | ''>('');
  private readonly chosenDays = signal<number | null>(null);
  protected readonly table = signal<ReportTable | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly option = computed(() => REPORT_OPTIONS.find((r) => r.type === this.type())!);
  protected readonly days = computed(() => this.chosenDays() ?? this.option().days?.value ?? null);
  protected readonly rows = computed(
    () => (this.table()?.rows ?? []).slice(0, MAX_ROWS) as (string | null)[][],
  );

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

  protected isNumber(column: ReportColumn): boolean {
    return column.kind !== 'TEXT' && column.kind !== 'DATE';
  }

  protected format(column: ReportColumn, value: string | null): string {
    if (value === null) {
      return '-';
    }
    switch (column.kind) {
      case 'MONEY':
        return formatMoney(Number(value), 'EUR');
      case 'PERCENT':
        return `${DECIMAL.format(Number(value))}%`;
      case 'INTEGER':
        return WHOLE.format(Number(value));
      case 'DATE':
        return formatDate(value);
      default:
        return value;
    }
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
