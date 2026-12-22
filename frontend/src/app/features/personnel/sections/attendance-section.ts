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
import { PersonalePresenzeService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { DataTableView } from '@shared/components/data-table/data-table';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { monthToClose } from '@shared/util/months';

type View = 'TOTALS' | 'DAYS';

/** Ore e assenze del mese, da mandare a chi prepara le paghe. */
@Component({
  selector: 'app-attendance-section',
  imports: [FormsModule, Alert, DataTableView],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="row filters">
        <label class="field"
          >Mese
          <input type="month" #m [value]="month()" (change)="setMonth(m.value)" />
        </label>
        <label class="field"
          >Dettaglio
          <select [(ngModel)]="view">
            <option value="TOTALS">Totali per persona</option>
            <option value="DAYS">Giorno per giorno</option>
          </select>
        </label>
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
export class AttendanceSection {
  private readonly api = inject(PersonalePresenzeService);
  private readonly downloads = inject(Downloads);

  protected readonly month = signal(monthToClose(new Date()));
  protected readonly view = signal<View>('TOTALS');
  protected readonly table = signal<DataTable | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly day = computed(() => `${this.month()}-01`);

  constructor() {
    effect((onCleanup) => {
      const request = this.api.attendanceTable({ month: this.day(), view: this.view() }).subscribe({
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

  protected setMonth(month: string): void {
    if (month) {
      this.month.set(month);
    }
  }

  protected save(format: 'XLSX' | 'CSV'): void {
    this.error.set(null);
    this.downloads
      .save(PersonalePresenzeService.AttendanceExportPath.replace('{month}', this.day()), {
        view: this.view(),
        format,
      })
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }
}
