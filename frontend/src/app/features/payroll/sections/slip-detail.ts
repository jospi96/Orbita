import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  OnInit,
  signal,
} from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import {
  PayEntryResponse,
  PayItemResponse,
  SlipLineResponse,
  SlipResponse,
} from '@core/api/generated/models';
import { CedoliniRegoleService, CedoliniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { formatDate, formatMoney, formatNumber } from '@shared/util/format';
import { Observable } from 'rxjs';
import { SlipKind } from '@shared/util/slip-labels';

const SECTIONS: readonly { code: SlipLineResponse['section']; label: string }[] = [
  { code: 'EARNINGS', label: 'Competenze' },
  { code: 'CONTRIBUTIONS', label: 'Contributi' },
  { code: 'TAXES', label: 'Imposte' },
  { code: 'OTHER', label: 'Bonus, addizionali e altre voci' },
];

/** Cedolino di una persona, con le voci aggiunte a mano. */
@Component({
  selector: 'app-slip-detail',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (slip(); as s) {
        <p class="muted">
          {{ s.agreementName }}, livello {{ s.level
          }}{{ s.partTimePercent < 100 ? ', part-time ' + number(s.partTimePercent) + '%' : '' }}.
          Paga mensile {{ money(s.monthlyPay) }}, oraria {{ money(s.hourlyPay) }}. Ore lavorate
          {{ number(s.workedHours) }}, ferie {{ number(s.vacationHours) }}, permessi
          {{ number(s.permitHours) }}.
        </p>
        @for (w of s.warnings; track w) {
          <app-alert tone="info">{{ w }}</app-alert>
        }
        <div class="scroll">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Voce</th>
                <th scope="col" class="num">Quantità o base</th>
                <th scope="col" class="num">Valore</th>
                <th scope="col" class="num">Importo</th>
              </tr>
            </thead>
            @for (g of groups(); track g.label) {
              <tbody>
                <tr>
                  <th scope="rowgroup" colspan="4" class="group">{{ g.label }}</th>
                </tr>
                @for (l of g.lines; track $index) {
                  <tr>
                    <td>{{ l.label }}</td>
                    <td class="num">{{ l.quantity === null ? '' : number(l.quantity) }}</td>
                    <td class="num">{{ l.rate === null ? '' : number(l.rate) }}</td>
                    <td class="num">{{ money(l.amount) }}</td>
                  </tr>
                }
              </tbody>
            }
            <tfoot>
              <tr>
                <td colspan="3"><strong>Netto in busta</strong></td>
                <td class="num">
                  <strong>{{ money(s.totals.net) }}</strong>
                </td>
              </tr>
            </tfoot>
          </table>
        </div>
        <p class="muted">
          Imponibile dei contributi {{ money(s.totals.contributionBase) }}, imponibile IRPEF
          {{ money(s.totals.taxable) }}, TFR maturato {{ money(s.totals.severance) }}, costo per
          l’azienda {{ money(s.totals.companyCost) }}.
        </p>
        @if (s.nextDues; as d) {
          <p class="muted">
            Addizionali da trattenere l’anno prossimo: regionale {{ money(d.region) }}, comunale
            {{ money(d.town) }}, acconto comunale {{ money(d.townAdvance) }}. TFR accantonato a fine
            anno {{ money(s.severanceFund ?? 0) }}.
          </p>
        }
        @if (s.pension; as x) {
          <p>
            {{ x.fundName }}: dal dipendente {{ money(x.employee) }}, dall’azienda
            {{ money(x.company) }}, TFR {{ money(x.severance) }}.
          </p>
        }
        @if (s.details; as d) {
          @if (d.seniority; as x) {
            <p>
              Scatti di anzianità maturati: {{ x.steps }} di {{ x.maxSteps }}.
              @if (x.nextOn; as next) {
                Prossimo scatto dal {{ date(next) }}, {{ money(x.stepAmount) }} al mese.
              }
            </p>
          }
          @if (leave().length) {
            <div class="scroll">
              <table class="table">
                <thead>
                  <tr>
                    <th scope="col">Ore a fine mese</th>
                    <th scope="col" class="num">Residuo anni precedenti</th>
                    <th scope="col" class="num">Maturato</th>
                    <th scope="col" class="num">Goduto</th>
                    <th scope="col" class="num">Residuo</th>
                  </tr>
                </thead>
                <tbody>
                  @for (l of leave(); track l.label) {
                    <tr>
                      <td>{{ l.label }}</td>
                      <td class="num">{{ number(l.hours.previous) }}</td>
                      <td class="num">{{ number(l.hours.accrued) }}</td>
                      <td class="num">{{ number(l.hours.taken) }}</td>
                      <td class="num">
                        <strong>{{ number(l.hours.left) }}</strong>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
          <p class="muted">
            Da inizio anno: imponibile dei contributi {{ money(d.year.contributionBase) }},
            imponibile IRPEF {{ money(d.year.taxable) }}, IRPEF trattenuta
            {{ money(d.year.taxPaid) }}, TFR in azienda {{ money(d.year.severance) }}.
            @if (s.pension) {
              Al fondo pensione: contributi {{ money(d.year.pension) }}, TFR
              {{ money(d.year.pensionSeverance) }}.
            }
          </p>
        }
        <div class="row">
          <button class="btn" type="button" (click)="download()">Scarica PDF</button>
        </div>
        @if (s.kind === 'ORDINARY' && !closed()) {
          <h3>Voci del mese</h3>
          @if (s.extraHours > 0) {
            <p class="muted">
              Ci sono {{ number(s.extraHours) }} ore oltre l’orario: per pagarle scegli una voce di
              straordinario.
            </p>
          }
          @for (x of s.entries; track x.id) {
            <div class="entry">
              <span>
                {{ x.itemName }}{{ x.note ? ', ' + x.note : '' }}:
                {{ x.quantity === null ? money(x.amount ?? 0) : number(x.quantity) + ' ore' }}
              </span>
              <button
                class="btn btn--ghost btn--small"
                type="button"
                [disabled]="busy()"
                (click)="remove(x)"
              >
                Togli
              </button>
            </div>
          } @empty {
            <p class="muted">Nessuna voce aggiunta.</p>
          }
          <form class="grid" #f="ngForm" (ngSubmit)="add(f)">
            <label class="field">
              Voce
              <select name="item" required [ngModel]="itemId()" (ngModelChange)="choose($event)">
                <option value="" disabled>Scegli</option>
                @for (i of items(); track i.id) {
                  <option [value]="i.id">{{ i.name }}</option>
                }
              </select>
            </label>
            <label class="field">
              {{ hourly() ? 'Ore' : 'Importo (€)' }}
              <input
                name="value"
                type="number"
                min="0.01"
                step="0.01"
                required
                [(ngModel)]="value"
              />
            </label>
            <label class="field">
              Nota
              <input name="note" maxlength="200" [(ngModel)]="note" />
            </label>
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Aggiungi
            </button>
          </form>
        }
      }
    </div>
  `,
  styles: `
    p,
    h3 {
      margin: 0;
    }
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
      font-variant-numeric: tabular-nums;
    }
    .group {
      text-align: left;
      padding-top: 0.75rem;
    }
    .entry {
      display: flex;
      gap: 0.75rem;
      align-items: center;
      justify-content: space-between;
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr));
      gap: 0.75rem;
      align-items: end;
    }
  `,
})
export class SlipDetail implements OnInit {
  private readonly api = inject(CedoliniService);
  private readonly setup = inject(CedoliniRegoleService);
  private readonly downloads = inject(Downloads);

  /** Primo giorno del mese. */
  readonly month = input.required<string>();
  readonly employeeId = input.required<string>();

  readonly kind = input<SlipKind>('ORDINARY');
  /** Vero se il mese è chiuso: le voci non si cambiano più. */
  readonly closed = input(false);

  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected readonly number = formatNumber;
  protected readonly slip = signal<SlipResponse | null>(null);
  protected readonly items = signal<PayItemResponse[]>([]);
  protected readonly itemId = signal('');
  protected readonly value = signal<number | null>(null);
  protected readonly note = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly hourly = computed(
    () => this.items().find((i) => i.id === this.itemId())?.unit === 'HOURS',
  );
  protected readonly groups = computed(() => {
    const lines = this.slip()?.lines ?? [];
    return SECTIONS.map((s) => ({
      label: s.label,
      lines: lines.filter((l) => l.section === s.code),
    })).filter((g) => g.lines.length);
  });

  protected readonly leave = computed(() => {
    const details = this.slip()?.details;
    return [
      { label: 'Ferie', hours: details?.vacation },
      { label: 'Permessi', hours: details?.permits },
    ].flatMap((l) => (l.hours ? [{ label: l.label, hours: l.hours }] : []));
  });

  ngOnInit(): void {
    this.run(this.api.payslipSlip({ ...this.key(), kind: this.kind() }));
    this.setup.payrollSetupItems().subscribe({
      next: (items) => this.items.set(items.filter((i) => i.active)),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  /** Per lo straordinario propone le ore oltre l'orario del mese. */
  protected choose(itemId: string): void {
    this.itemId.set(itemId);
    const extra = this.slip()?.extraHours ?? 0;
    if (this.hourly() && extra > 0 && this.value() === null) {
      this.value.set(extra);
    }
  }

  protected add(form: NgForm): void {
    const value = this.value() ?? undefined;
    const body = {
      itemId: this.itemId(),
      note: this.note().trim() || undefined,
      ...(this.hourly() ? { quantity: value } : { amount: value }),
    };
    this.run(this.api.payslipAddEntry({ ...this.key(), body }), () => {
      this.itemId.set('');
      this.value.set(null);
      this.note.set('');
      form.form.markAsPristine();
    });
  }

  protected remove(entry: PayEntryResponse): void {
    this.run(this.api.payslipDeleteEntry({ ...this.key(), entryId: entry.id }));
  }

  protected download(): void {
    this.downloads
      .save(
        `/api/v1/payroll/months/${this.month()}/slips/${this.employeeId()}/pdf?kind=${this.kind()}`,
      )
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }

  private key(): { month: string; employeeId: string } {
    return { month: this.month(), employeeId: this.employeeId() };
  }

  private run(request: Observable<SlipResponse>, done?: () => void): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (slip) => {
        this.busy.set(false);
        this.slip.set(slip);
        done?.();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
