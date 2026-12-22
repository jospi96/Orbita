import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { DataTable, TableColumn } from '@core/api/generated/models';
import { formatDate, formatMoney } from '@shared/util/format';

const DECIMAL = new Intl.NumberFormat('it', { minimumFractionDigits: 1 });
const HOURS = new Intl.NumberFormat('it', { maximumFractionDigits: 2 });
const WHOLE = new Intl.NumberFormat('it');

/** Righe mostrate a schermo: oltre conviene il file. */
const MAX_ROWS = 500;

/** Tabella di un report preparata dal server, con totali e avvertenze. */
@Component({
  selector: 'app-data-table',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let t = table();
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
                  <td
                    [class.number]="isNumber(t.columns[$index])"
                    [class.negative]="isNegative(t.columns[$index], cell)"
                  >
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
  `,
  styles: `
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
    .negative {
      color: var(--color-danger);
    }
    p {
      margin: 0;
    }
    .note {
      font-size: 0.8125rem;
    }
  `,
})
export class DataTableView {
  readonly table = input.required<DataTable>();
  readonly loading = input(false);

  protected readonly maxRows = MAX_ROWS;
  protected readonly rows = computed(
    () => this.table().rows.slice(0, MAX_ROWS) as (string | null)[][],
  );

  protected isNumber(column: TableColumn): boolean {
    return column.kind !== 'TEXT' && column.kind !== 'DATE';
  }

  protected isNegative(column: TableColumn, value: string | null): boolean {
    return this.isNumber(column) && Number(value) < 0;
  }

  protected format(column: TableColumn, value: string | null): string {
    if (value === null) {
      return '-';
    }
    switch (column.kind) {
      case 'HOURS':
        return HOURS.format(Number(value));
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
}
