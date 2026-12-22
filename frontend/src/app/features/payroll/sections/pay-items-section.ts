import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PayItemRequest, PayItemResponse } from '@core/api/generated/models';
import { CedoliniRegoleService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { formatNumber } from '@shared/util/format';

const EMPTY: PayItemRequest = {
  name: '',
  kind: 'EARNING',
  unit: 'AMOUNT',
  hourlyPercent: 100,
  contributed: true,
  taxed: true,
  severance: false,
  active: true,
};

/** Voci che si possono aggiungere a un cedolino. */
@Component({
  selector: 'app-pay-items-section',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error() && !editing()) {
        <app-alert>{{ error() }}</app-alert>
      }
      <div class="row">
        <button class="btn btn--primary" type="button" (click)="edit(null)">Nuova voce</button>
      </div>
      <div class="card scroll">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Voce</th>
              <th scope="col">Calcolo</th>
              <th scope="col">Entra in</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (i of items(); track i.id) {
              <tr>
                <td>
                  {{ i.name }}
                  @if (!i.active) {
                    <span class="badge">Non usata</span>
                  }
                </td>
                <td>{{ rule(i) }}</td>
                <td>{{ bases(i) }}</td>
                <td class="actions">
                  <button class="btn btn--small" type="button" (click)="edit(i)">Modifica</button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (editing(); as i) {
      <app-modal [label]="id() ? 'Modifica la voce' : 'Nuova voce'" (closed)="editing.set(null)">
        <form class="stack" #f="ngForm" (ngSubmit)="save(i)">
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          <label class="field">
            Nome
            <input name="name" required maxlength="100" [(ngModel)]="i.name" />
          </label>
          <div class="grid-2">
            <label class="field">
              Tipo
              <select name="kind" [(ngModel)]="i.kind">
                <option value="EARNING">Si aggiunge</option>
                <option value="DEDUCTION">Si toglie</option>
              </select>
            </label>
            <label class="field">
              Si scrive
              <select name="unit" [(ngModel)]="i.unit">
                <option value="AMOUNT">Un importo</option>
                <option value="HOURS">Un numero di ore</option>
              </select>
            </label>
            @if (i.unit === 'HOURS') {
              <label class="field">
                Percentuale della paga oraria
                <input
                  name="hourlyPercent"
                  type="number"
                  min="0"
                  max="999"
                  step="0.01"
                  required
                  [(ngModel)]="i.hourlyPercent"
                />
                <small>125 per uno straordinario pagato il 25% in più.</small>
              </label>
            }
          </div>
          <label class="check">
            <input name="contributed" type="checkbox" [(ngModel)]="i.contributed" />
            Ci si pagano i contributi
          </label>
          <label class="check">
            <input name="taxed" type="checkbox" [(ngModel)]="i.taxed" />
            Ci si paga l’IRPEF
          </label>
          <label class="check">
            <input name="severance" type="checkbox" [(ngModel)]="i.severance" />
            Conta per il TFR
          </label>
          <label class="check">
            <input name="active" type="checkbox" [(ngModel)]="i.active" />
            Si può scegliere nei cedolini
          </label>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Salva
            </button>
          </div>
        </form>
      </app-modal>
    }
  `,
  styles: `
    .scroll {
      overflow-x: auto;
    }
  `,
})
export class PayItemsSection {
  private readonly api = inject(CedoliniRegoleService);

  protected readonly items = signal<PayItemResponse[]>([]);
  protected readonly editing = signal<PayItemRequest | null>(null);
  protected readonly id = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected rule(item: PayItemResponse): string {
    const sign = item.kind === 'EARNING' ? 'Si aggiunge' : 'Si toglie';
    return item.unit === 'HOURS'
      ? `${sign}, a ore al ${formatNumber(item.hourlyPercent)}%`
      : `${sign}, importo`;
  }

  protected bases(item: PayItemResponse): string {
    const names = [
      item.contributed ? 'contributi' : '',
      item.taxed ? 'IRPEF' : '',
      item.severance ? 'TFR' : '',
    ].filter(Boolean);
    return names.length ? names.join(', ') : 'Solo nel netto';
  }

  protected edit(item: PayItemResponse | null): void {
    this.error.set(null);
    this.id.set(item?.id ?? null);
    this.editing.set({ ...(item ?? EMPTY) });
  }

  protected save(body: PayItemRequest): void {
    const id = this.id();
    this.busy.set(true);
    this.error.set(null);
    (id
      ? this.api.payrollSetupUpdateItem({ id, body })
      : this.api.payrollSetupCreateItem({ body })
    ).subscribe({
      next: () => {
        this.busy.set(false);
        this.editing.set(null);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.payrollSetupItems().subscribe({
      next: (items) => this.items.set(items),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
