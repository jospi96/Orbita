import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  PensionFundRequest,
  PensionFundResponse,
  PensionReportResponse,
} from '@core/api/generated/models';
import { FondiPensioneService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { Downloads } from '@shared/util/download';
import { formatDate, formatMoney, formatNumber, isoDay } from '@shared/util/format';
import { Observable } from 'rxjs';

/** Fondi pensione dell'azienda e distinte da mandare per ogni periodo. */
@Component({
  selector: 'app-pension-section',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error() && !editing()) {
        <app-alert>{{ error() }}</app-alert>
      }
      <section class="card stack">
        <div class="head">
          <h2>Comunicazioni ai fondi</h2>
          <label class="field">
            Anno
            <input
              type="number"
              min="2020"
              max="2100"
              [ngModel]="year()"
              (ngModelChange)="changeYear($event)"
            />
          </label>
        </div>
        <p class="muted">
          Una distinta per ogni periodo, con le somme dei mesi chiusi. Scaricala, mandala dal sito
          del fondo insieme al bonifico e segnala qui come inviata.
        </p>
        <div class="scroll">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Periodo e fondo</th>
                <th scope="col" class="num">Dipendenti</th>
                <th scope="col" class="num">Azienda</th>
                <th scope="col" class="num">TFR</th>
                <th scope="col" class="num">Totale</th>
                <th scope="col">Stato</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (r of reports(); track r.fundId + r.from) {
                <tr>
                  <td>
                    {{ r.label }}
                    <small class="muted">
                      {{ r.fundName }}, {{ r.members }}
                      {{ r.members === 1 ? 'iscritto' : 'iscritti' }}
                    </small>
                    @if (r.reference) {
                      <small class="muted">Causale: {{ r.reference }}</small>
                    }
                    @if (r.iban) {
                      <small class="muted">IBAN: {{ r.iban }}</small>
                    }
                  </td>
                  <td class="num">{{ money(r.employee) }}</td>
                  <td class="num">{{ money(r.company) }}</td>
                  <td class="num">{{ money(r.severance) }}</td>
                  <td class="num">
                    <strong>{{ money(r.total) }}</strong>
                  </td>
                  <td>
                    @if (r.sentOn) {
                      <span class="badge badge--success">Inviata il {{ date(r.sentOn) }}</span>
                      @if (r.sentTotal !== r.total) {
                        <span class="badge badge--warning">
                          Cambiata dopo l’invio: era {{ money(r.sentTotal ?? 0) }}
                        </span>
                      }
                    } @else if (r.openMonths) {
                      <span class="badge">
                        {{ r.openMonths === 1 ? '1 mese' : r.openMonths + ' mesi' }} da chiudere
                      </span>
                    } @else {
                      <span class="badge badge--warning">
                        {{ r.dueOn < today ? 'Scaduta il' : 'Da inviare entro il' }}
                        {{ date(r.dueOn) }}
                      </span>
                    }
                    @if (!r.official) {
                      <small class="muted">Mesi di prova: non mandarla al fondo</small>
                    }
                  </td>
                  <td class="actions">
                    <button class="btn btn--small" type="button" (click)="download(r, 'XLSX')">
                      Excel
                    </button>
                    <button class="btn btn--small" type="button" (click)="download(r, 'CSV')">
                      CSV
                    </button>
                    @if (r.sentOn) {
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        [disabled]="busy()"
                        (click)="undo(r)"
                      >
                        Annulla invio
                      </button>
                    } @else if (!r.openMonths) {
                      <button
                        class="btn btn--primary btn--small"
                        type="button"
                        [disabled]="busy()"
                        (click)="sent(r)"
                      >
                        Segna inviata
                      </button>
                    }
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="7" class="muted">
                    Nessuna distinta nel {{ year() }}: compaiono quando chiudi un mese con almeno un
                    iscritto.
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>
      <section class="card stack">
        <div class="head">
          <h2>Fondi pensione</h2>
          <button class="btn btn--primary" type="button" (click)="edit(null)">Nuovo fondo</button>
        </div>
        <p class="muted">
          Chi si iscrive lo scegli in Cedolini del mese, nei dati fiscali della persona.
        </p>
        @if (proposals().length) {
          <div class="row">
            <span class="muted">Già compilati:</span>
            @for (t of proposals(); track t.name) {
              <button class="btn btn--small" type="button" (click)="propose(t)">
                {{ t.name }}
              </button>
            }
          </div>
        }
        <div class="scroll">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Fondo</th>
                <th scope="col" class="num">Dipendente</th>
                <th scope="col" class="num">Azienda</th>
                <th scope="col" class="num">TFR</th>
                <th scope="col">Versamenti</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (x of funds(); track x.id) {
                <tr>
                  <td>
                    {{ x.name }}
                    <small class="muted">
                      {{
                        x.base === 'BASE_PAY'
                          ? 'Sulla paga base'
                          : 'Sulla retribuzione utile al TFR'
                      }}
                    </small>
                  </td>
                  <td class="num">{{ number(x.employeePercent) }}%</td>
                  <td class="num">{{ number(x.companyPercent) }}%</td>
                  <td class="num">{{ number(x.severancePercent) }}%</td>
                  <td>
                    {{ x.period === 'QUARTER' ? 'Ogni tre mesi' : 'Ogni mese' }}, entro il
                    {{ x.dueDay }}
                  </td>
                  <td class="actions">
                    <button class="btn btn--small" type="button" (click)="edit(x)">Modifica</button>
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="remove(x)"
                    >
                      Elimina
                    </button>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="6" class="muted">Nessun fondo: il TFR di tutti resta in azienda.</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    </div>
    @if (editing(); as x) {
      <app-modal label="Fondo pensione" (closed)="editing.set(null)">
        <form class="stack" #f="ngForm" (ngSubmit)="save(x)">
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          @if (x.notes) {
            <app-alert tone="info">{{ x.notes }}</app-alert>
          }
          <div class="grid-2">
            <label class="field">
              Nome
              <input name="name" required maxlength="150" [(ngModel)]="x.name" />
            </label>
            <label class="field">
              Numero dell’albo COVIP
              <input name="registerNumber" maxlength="20" [(ngModel)]="x.registerNumber" />
            </label>
            <label class="field">
              Percentuali calcolate su
              <select name="base" [(ngModel)]="x.base">
                <option value="BASE_PAY">Paga base del contratto</option>
                <option value="SEVERANCE_PAY">Retribuzione utile al TFR</option>
              </select>
            </label>
            @for (p of percents; track p.key) {
              <label class="field">
                {{ p.label }}
                <input
                  type="number"
                  min="0"
                  max="100"
                  step="0.001"
                  required
                  [name]="p.key"
                  [(ngModel)]="x[p.key]"
                />
              </label>
            }
            <label class="field">
              Versamenti
              <select name="period" [(ngModel)]="x.period">
                <option value="QUARTER">Ogni tre mesi</option>
                <option value="MONTH">Ogni mese</option>
              </select>
            </label>
            <label class="field">
              Entro il giorno (del mese dopo)
              <input name="dueDay" type="number" min="1" max="28" required [(ngModel)]="x.dueDay" />
            </label>
            <label class="field">
              IBAN del fondo
              <input name="iban" maxlength="42" [(ngModel)]="x.iban" />
            </label>
            <label class="field">
              Causale del bonifico
              <input name="referencePattern" maxlength="140" [(ngModel)]="x.referencePattern" />
              <small>{{ placeholders }}</small>
            </label>
          </div>
          <label class="field">
            Note
            <textarea name="notes" rows="2" maxlength="1000" [(ngModel)]="x.notes"></textarea>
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
    p,
    h2 {
      margin: 0;
    }
    h2 {
      font-size: 1.1rem;
    }
    .head {
      display: flex;
      gap: 1rem;
      align-items: center;
      justify-content: space-between;
    }
    .head input {
      width: 7rem;
    }
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
      font-variant-numeric: tabular-nums;
    }
    td small {
      display: block;
    }
    .actions {
      white-space: nowrap;
      text-align: right;
    }
    .actions .btn + .btn {
      margin-left: 0.5rem;
    }
  `,
})
export class PensionSection {
  private readonly api = inject(FondiPensioneService);
  private readonly downloads = inject(Downloads);

  protected readonly percents = [
    { key: 'employeePercent', label: 'Contributo del dipendente (%)' },
    { key: 'companyPercent', label: 'Contributo dell’azienda (%)' },
    { key: 'severancePercent', label: 'TFR al fondo (%)' },
  ] as const;
  protected readonly placeholders = 'Puoi usare {cf}, {azienda}, {anno} e {periodo}.';
  protected readonly money = formatMoney;
  protected readonly number = formatNumber;
  protected readonly date = formatDate;
  protected readonly today = isoDay(new Date());
  protected readonly year = signal(new Date().getFullYear());
  protected readonly funds = signal<PensionFundResponse[]>([]);
  protected readonly reports = signal<PensionReportResponse[]>([]);
  protected readonly templates = signal<PensionFundRequest[]>([]);
  protected readonly editing = signal<PensionFundRequest | null>(null);
  private readonly id = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.pensionTemplates().subscribe({
      next: (templates) => this.templates.set(templates),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    this.load();
  }

  /** Modelli non ancora aggiunti. */
  protected proposals(): PensionFundRequest[] {
    return this.templates().filter((t) => !this.funds().some((x) => x.name === t.name));
  }

  protected changeYear(year: number | null): void {
    if (year && year >= 2020 && year <= 2100) {
      this.year.set(year);
      this.loadReports();
    }
  }

  protected propose(template: PensionFundRequest): void {
    this.open(null, { ...template });
  }

  /** I campi vuoti arrivano nulli e si rimandano assenti. */
  private toRequest(fund: PensionFundResponse): PensionFundRequest {
    return {
      name: fund.name,
      registerNumber: fund.registerNumber ?? undefined,
      iban: fund.iban ?? undefined,
      base: fund.base,
      employeePercent: fund.employeePercent,
      companyPercent: fund.companyPercent,
      severancePercent: fund.severancePercent,
      period: fund.period,
      dueDay: fund.dueDay,
      referencePattern: fund.referencePattern ?? undefined,
      notes: fund.notes ?? undefined,
    };
  }

  protected edit(fund: PensionFundResponse | null): void {
    this.open(
      fund?.id ?? null,
      fund
        ? this.toRequest(fund)
        : {
            name: '',
            base: 'SEVERANCE_PAY',
            employeePercent: 0,
            companyPercent: 0,
            severancePercent: 100,
            period: 'QUARTER',
            dueDay: 16,
          },
    );
  }

  private open(id: string | null, fund: PensionFundRequest): void {
    this.error.set(null);
    this.id.set(id);
    this.editing.set(fund);
  }

  protected save(fund: PensionFundRequest): void {
    const id = this.id();
    const body = {
      ...fund,
      registerNumber: fund.registerNumber?.trim() || undefined,
      iban: fund.iban?.replace(/\s/g, '').toUpperCase() || undefined,
      referencePattern: fund.referencePattern?.trim() || undefined,
      notes: fund.notes?.trim() || undefined,
    };
    this.run(id ? this.api.pensionUpdate({ id, body }) : this.api.pensionCreate({ body }));
  }

  protected remove(fund: PensionFundResponse): void {
    if (confirm(`Eliminare il fondo ${fund.name}?`)) {
      this.run(this.api.pensionDelete({ id: fund.id }));
    }
  }

  protected sent(report: PensionReportResponse): void {
    this.run(this.api.pensionMarkSent({ fundId: report.fundId, from: report.from }));
  }

  protected undo(report: PensionReportResponse): void {
    this.run(this.api.pensionUndoSent({ fundId: report.fundId, from: report.from }));
  }

  protected download(report: PensionReportResponse, format: 'XLSX' | 'CSV'): void {
    this.downloads
      .save(`/api/v1/payroll/pension/reports/${report.fundId}/${report.from}/file`, { format })
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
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
    this.api.pensionFunds().subscribe({
      next: (funds) => this.funds.set(funds),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    this.loadReports();
  }

  private loadReports(): void {
    this.api.pensionReports({ year: this.year() }).subscribe({
      next: (reports) => this.reports.set(reports),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
