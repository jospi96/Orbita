import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BracketDto, LocalTaxRequest, LocalTaxResponse } from '@core/api/generated/models';
import { CedoliniRegoleService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { formatMoney, formatNumber } from '@shared/util/format';
import { Observable } from 'rxjs';
import { BracketsEditor } from './brackets-editor';

/** Addizionali di regioni e comuni in cui abitano i dipendenti. */
@Component({
  selector: 'app-local-taxes-section',
  imports: [FormsModule, Alert, Modal, BracketsEditor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error() && !editing()) {
        <app-alert>{{ error() }}</app-alert>
      }
      <p class="muted">
        Aggiungi regioni e comuni in cui abitano i dipendenti, con le aliquote pubblicate dal
        Dipartimento delle finanze. Servono a calcolare le addizionali da trattenere l’anno dopo.
      </p>
      <div class="row">
        <button class="btn btn--primary" type="button" (click)="edit(null)">
          Nuova addizionale
        </button>
      </div>
      <div class="card scroll">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Regione o comune</th>
              <th scope="col">Reddito del</th>
              <th scope="col">Aliquote</th>
              <th scope="col">Esente fino a</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (t of taxes(); track t.id) {
              <tr>
                <td>
                  {{ t.name }}
                  <small class="muted">{{ t.kind === 'REGION' ? 'Regione' : 'Comune' }}</small>
                </td>
                <td>{{ t.incomeYear }}</td>
                <td>{{ rates(t.brackets) }}</td>
                <td>{{ t.exemptIncome ? money(t.exemptIncome) : '' }}</td>
                <td class="actions">
                  <button class="btn btn--small" type="button" (click)="edit(t)">Modifica</button>
                  <button
                    class="btn btn--ghost btn--small"
                    type="button"
                    [disabled]="busy()"
                    (click)="remove(t)"
                  >
                    Elimina
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">Nessuna addizionale ancora.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (editing(); as t) {
      <app-modal label="Addizionale" (closed)="editing.set(null)">
        <form class="stack" #f="ngForm" (ngSubmit)="save(t)">
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          <div class="grid-2">
            <label class="field">
              Tipo
              <select name="kind" [(ngModel)]="t.kind">
                <option value="REGION">Regionale</option>
                <option value="TOWN">Comunale</option>
              </select>
            </label>
            <label class="field">
              Nome della regione o del comune
              <input name="name" required maxlength="100" [(ngModel)]="t.name" />
            </label>
            <label class="field">
              Anno del reddito
              <input
                name="incomeYear"
                type="number"
                min="2020"
                max="2100"
                required
                [(ngModel)]="t.incomeYear"
              />
            </label>
            <label class="field">
              Reddito esente (€)
              <input
                name="exemptIncome"
                type="number"
                min="0"
                step="0.01"
                required
                [(ngModel)]="t.exemptIncome"
              />
              <small>Sopra questo reddito si paga su tutto.</small>
            </label>
          </div>
          <app-brackets-editor
            label="Aliquote"
            name="local"
            [brackets]="t.brackets"
            (bracketsChange)="editing.set({ ...t, brackets: $event })"
          />
          <div class="row">
            <button
              class="btn btn--primary"
              type="submit"
              [disabled]="busy() || f.invalid || !t.brackets.length"
            >
              Salva
            </button>
          </div>
        </form>
      </app-modal>
    }
  `,
  styles: `
    p {
      margin: 0;
    }
    .scroll {
      overflow-x: auto;
    }
    td small {
      display: block;
    }
    .actions .btn + .btn {
      margin-left: 0.5rem;
    }
  `,
})
export class LocalTaxesSection {
  private readonly api = inject(CedoliniRegoleService);

  protected readonly money = formatMoney;
  protected readonly taxes = signal<LocalTaxResponse[]>([]);
  protected readonly editing = signal<LocalTaxRequest | null>(null);
  private readonly id = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected rates(brackets: BracketDto[]): string {
    return brackets.map((b) => `${formatNumber(b.percent)}%`).join(', ');
  }

  protected edit(tax: LocalTaxResponse | null): void {
    this.error.set(null);
    this.id.set(tax?.id ?? null);
    this.editing.set(
      tax
        ? structuredClone(tax)
        : {
            kind: 'REGION',
            name: '',
            incomeYear: new Date().getFullYear(),
            exemptIncome: 0,
            brackets: [{ upTo: null, percent: 0 }],
          },
    );
  }

  protected save(body: LocalTaxRequest): void {
    const id = this.id();
    this.run(
      id
        ? this.api.payrollSetupUpdateLocalTax({ id, body })
        : this.api.payrollSetupCreateLocalTax({ body }),
    );
  }

  protected remove(tax: LocalTaxResponse): void {
    if (confirm(`Eliminare l’addizionale di ${tax.name} per il ${tax.incomeYear}?`)) {
      this.run(this.api.payrollSetupDeleteLocalTax({ id: tax.id }));
    }
  }

  private run(request: Observable<unknown>): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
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
    this.api.payrollSetupLocalTaxes().subscribe({
      next: (taxes) => this.taxes.set(taxes),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
