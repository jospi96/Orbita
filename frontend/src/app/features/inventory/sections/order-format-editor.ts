import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { OrderFormatColumnDto, OrderFormatResponse } from '@core/api/generated/models';
import { MagazzinoFornitoriService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ORDER_EXPORT_DEFAULT_HEADERS, ORDER_EXPORT_FIELD_LABELS } from './labels';

type Field = OrderFormatColumnDto['field'];

/** Riga dell'editor: tutti i campi, attivi o no, nell'ordine delle colonne. */
export interface FormatRow {
  field: Field;
  header: string;
  enabled: boolean;
}

const ALL_FIELDS = Object.keys(ORDER_EXPORT_FIELD_LABELS) as Field[];

/** Formato del file d'ordine di un fornitore: colonne, intestazioni, separatore e decimali. */
@Component({
  selector: 'app-order-format-editor',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Formato ordine</h2>
      <p class="muted">
        Scegli i campi del file CSV che mandi al fornitore, l'ordine delle colonne e come si
        chiamano.
        @if (loaded() && !custom()) {
          Ora usa il formato predefinito.
        }
      </p>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (loaded()) {
        <div class="row">
          <label class="field">
            Separatore
            <select name="separator" [(ngModel)]="separator">
              <option value=";">Punto e virgola ( ; )</option>
              <option value=",">Virgola ( , )</option>
              <option value="|">Barra verticale ( | )</option>
              <option value="&#9;">Tabulazione</option>
            </select>
          </label>
          <label class="check">
            <input type="checkbox" name="decimalComma" [(ngModel)]="decimalComma" />
            Decimali con la virgola (5,00)
          </label>
          <label class="check">
            <input type="checkbox" name="includeHeader" [(ngModel)]="includeHeader" />
            Riga di intestazione
          </label>
        </div>
        <table class="table">
          <thead>
            <tr>
              <th>Esporta</th>
              <th>Campo</th>
              <th>Nome della colonna</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (r of rows(); track r.field; let i = $index, last = $last) {
              <tr [class.off]="!r.enabled">
                <td>
                  <input
                    type="checkbox"
                    [attr.aria-label]="'Esporta ' + labels[r.field]"
                    [(ngModel)]="r.enabled"
                  />
                </td>
                <td>{{ labels[r.field] }}</td>
                <td>
                  <input
                    maxlength="60"
                    [attr.aria-label]="'Colonna di ' + labels[r.field]"
                    [disabled]="!r.enabled"
                    [(ngModel)]="r.header"
                  />
                </td>
                <td class="actions">
                  <button
                    class="btn btn--small btn--ghost"
                    type="button"
                    [disabled]="i === 0"
                    [attr.aria-label]="'Sposta su ' + labels[r.field]"
                    (click)="move(i, -1)"
                  >
                    ↑
                  </button>
                  <button
                    class="btn btn--small btn--ghost"
                    type="button"
                    [disabled]="last"
                    [attr.aria-label]="'Sposta giù ' + labels[r.field]"
                    (click)="move(i, 1)"
                  >
                    ↓
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
        <p class="muted">Anteprima: {{ preview() }}</p>
        <div class="row">
          <button class="btn btn--primary" type="button" [disabled]="busy()" (click)="save()">
            Salva formato
          </button>
          <button class="btn btn--ghost" type="button" [disabled]="busy()" (click)="reset()">
            Torna al predefinito
          </button>
        </div>
        <p class="muted">
          Per ora l'ordine si manda con il file CSV. Il collegamento alle API del fornitore si
          aggiungerà qui.
        </p>
      }
    </div>
  `,
  styles: `
    .check {
      display: flex;
      gap: 0.5rem;
      align-items: center;
    }
    .actions {
      text-align: right;
      white-space: nowrap;
    }
    .off td {
      opacity: 0.6;
    }
  `,
})
export class OrderFormatEditor {
  private readonly api = inject(MagazzinoFornitoriService);

  readonly supplierId = input.required<string>();

  protected readonly labels = ORDER_EXPORT_FIELD_LABELS;
  protected readonly rows = signal<FormatRow[]>([]);
  protected readonly loaded = signal(false);
  protected readonly custom = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected separator = ';';
  protected decimalComma = true;
  protected includeHeader = true;

  constructor() {
    effect(() => {
      const id = this.supplierId();
      this.loaded.set(false);
      this.notice.set(null);
      this.api.supplierOrderFormat({ id }).subscribe({
        next: (format) => this.apply(format),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
    });
  }

  protected move(index: number, delta: number): void {
    this.rows.update((list) => {
      const next = [...list];
      const [row] = next.splice(index, 1);
      next.splice(index + delta, 0, row);
      return next;
    });
  }

  protected preview(): string {
    const sep = this.separator === '\t' ? ' ⇥ ' : this.separator;
    return this.enabledColumns()
      .map((c) => c.header)
      .join(sep);
  }

  protected save(): void {
    const columns = this.enabledColumns();
    if (!columns.length) {
      this.error.set('Scegli almeno un campo da esportare.');
      return;
    }
    if (columns.some((c) => !c.header)) {
      this.error.set('Ogni colonna esportata deve avere un nome.');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.api
      .supplierSaveOrderFormat({
        id: this.supplierId(),
        body: {
          separator: this.separator,
          decimalComma: this.decimalComma,
          includeHeader: this.includeHeader,
          columns,
        },
      })
      .subscribe({
        next: (format) => {
          this.busy.set(false);
          this.apply(format);
          this.notice.set('Formato salvato.');
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }

  /** Rimette colonne e intestazioni predefinite; si salvano con "Salva formato". */
  protected reset(): void {
    this.separator = ';';
    this.decimalComma = true;
    this.includeHeader = true;
    const defaults: Field[] = [
      'SUPPLIER_CODE',
      'VARIANT_CODE',
      'DESCRIPTION',
      'QUANTITY',
      'UNIT_COST',
    ];
    this.rows.set(
      rowsFor(defaults.map((field) => ({ field, header: ORDER_EXPORT_DEFAULT_HEADERS[field] }))),
    );
  }

  private enabledColumns(): OrderFormatColumnDto[] {
    return this.rows()
      .filter((r) => r.enabled)
      .map((r) => ({ field: r.field, header: r.header.trim() }));
  }

  private apply(format: OrderFormatResponse): void {
    this.separator = format.separator;
    this.decimalComma = format.decimalComma;
    this.includeHeader = format.includeHeader;
    this.custom.set(format.custom);
    this.rows.set(rowsFor(format.columns));
    this.loaded.set(true);
  }
}

/** Le colonne scelte per prime, poi gli altri campi spenti con il nome proposto. */
function rowsFor(columns: OrderFormatColumnDto[]): FormatRow[] {
  const chosen = columns.map((c) => ({ field: c.field, header: c.header, enabled: true }));
  const rest = ALL_FIELDS.filter((f) => !columns.some((c) => c.field === f)).map((field) => ({
    field,
    header: ORDER_EXPORT_DEFAULT_HEADERS[field],
    enabled: false,
  }));
  return [...chosen, ...rest];
}
