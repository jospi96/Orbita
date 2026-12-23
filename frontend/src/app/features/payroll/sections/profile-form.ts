import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  OnInit,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LocalTaxResponse, PayProfileDto, PensionFundResponse } from '@core/api/generated/models';
import {
  CedoliniRegoleService,
  CedoliniService,
  FondiPensioneService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Dati di una persona che cambiano le imposte del cedolino. */
@Component({
  selector: 'app-profile-form',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (profile(); as p) {
      <form class="stack" #f="ngForm" (ngSubmit)="save(p)">
        <div class="grid-2">
          <label class="field">
            Regione di residenza
            <input name="region" maxlength="100" list="payroll-regions" [(ngModel)]="p.region" />
          </label>
          <label class="field">
            Comune di residenza
            <input name="town" maxlength="100" list="payroll-towns" [(ngModel)]="p.town" />
          </label>
          <label class="field">
            Altri redditi dell’anno (€)
            <input
              name="otherIncome"
              type="number"
              min="0"
              step="0.01"
              required
              [(ngModel)]="p.otherIncome"
            />
          </label>
          <label class="field">
            Detrazioni per familiari e altre, all’anno (€)
            <input
              name="otherDeductions"
              type="number"
              min="0"
              step="0.01"
              required
              [(ngModel)]="p.otherDeductions"
            />
          </label>
        </div>
        <datalist id="payroll-regions">
          @for (name of regions(); track name) {
            <option [value]="name"></option>
          }
        </datalist>
        <datalist id="payroll-towns">
          @for (name of towns(); track name) {
            <option [value]="name"></option>
          }
        </datalist>
        <label class="check">
          <input name="bonuses" type="checkbox" [(ngModel)]="p.bonuses" />
          Riconosci in busta la somma esente e il trattamento integrativo
        </label>
        <label class="check">
          <input name="fixedTerm" type="checkbox" [(ngModel)]="p.fixedTerm" />
          Contratto a termine (ha una detrazione minima più alta)
        </label>
        <fieldset>
          <legend>Fondo pensione</legend>
          <label class="field">
            Dove va il TFR
            <select
              name="pensionFund"
              [ngModel]="p.pension?.fundId ?? ''"
              (ngModelChange)="choose(p, $event)"
            >
              <option value="">Resta in azienda</option>
              @for (x of funds(); track x.id) {
                <option [value]="x.id">{{ x.name }}</option>
              }
            </select>
            @if (!funds().length) {
              <small>I fondi si aggiungono nella scheda Fondi pensione.</small>
            }
          </label>
          @if (p.pension; as x) {
            <div class="grid-2 pension">
              <label class="field">
                Versamenti dal (primo mese)
                <input name="pensionFrom" type="date" required [(ngModel)]="x.from" />
              </label>
              <label class="field">
                Fino al (vuoto se continuano)
                <input name="pensionUntil" type="date" [(ngModel)]="x.until" />
              </label>
              @for (q of percents; track q.key) {
                <label class="field">
                  {{ q.label }}
                  <input
                    type="number"
                    min="0"
                    max="100"
                    step="0.001"
                    required
                    [name]="'pension-' + q.key"
                    [(ngModel)]="x[q.key]"
                  />
                </label>
              }
            </div>
            <label class="check">
              <input name="pensionAutomatic" type="checkbox" [(ngModel)]="x.automatic" />
              Iscrizione automatica (silenzio-assenso)
            </label>
          }
        </fieldset>
        <fieldset>
          <legend>Addizionali da trattenere nel {{ year() }}</legend>
          <div class="grid-2">
            @for (d of dues; track d.key) {
              <label class="field">
                {{ d.label }}
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  required
                  [name]="'due-' + d.key"
                  [(ngModel)]="p.dues[d.key]"
                />
                <small>{{ d.hint }}</small>
              </label>
            }
          </div>
        </fieldset>
        <fieldset>
          <legend>Prima di Orbita, nel {{ year() }}</legend>
          <p class="muted">
            Se le paghe dei primi mesi le ha fatte un altro programma, scrivi qui i totali: servono
            al conguaglio di fine anno.
          </p>
          <div class="grid-2">
            <label class="field">
              Primo mese calcolato da Orbita (1–12)
              <input
                name="fromMonth"
                type="number"
                min="1"
                max="12"
                step="1"
                required
                [(ngModel)]="p.opening.fromMonth"
              />
            </label>
            @for (o of opening; track o.key) {
              <label class="field">
                {{ o.label }}
                <input
                  type="number"
                  min="0"
                  required
                  [step]="o.key === 'days' ? 1 : 0.01"
                  [name]="'opening-' + o.key"
                  [(ngModel)]="p.opening[o.key]"
                />
              </label>
            }
          </div>
        </fieldset>
        <div class="row">
          <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
            Salva
          </button>
        </div>
      </form>
    }
  `,
  styles: `
    fieldset p {
      margin: 0 0 0.75rem;
    }
    fieldset {
      margin: 0;
      padding: 0.75rem 1rem 1rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
    }
    .pension {
      margin: 0.75rem 0;
    }
    legend {
      padding: 0 0.35rem;
      font-weight: 600;
    }
  `,
})
export class ProfileForm implements OnInit {
  private readonly api = inject(CedoliniService);
  private readonly setup = inject(CedoliniRegoleService);
  private readonly pension = inject(FondiPensioneService);

  readonly employeeId = input.required<string>();
  readonly year = input.required<number>();
  readonly saved = output<void>();

  protected readonly dues = [
    {
      key: 'region',
      label: 'Regionale, saldo dell’anno prima (€)',
      hint: 'In 11 rate, da gennaio a novembre.',
    },
    {
      key: 'town',
      label: 'Comunale, saldo dell’anno prima (€)',
      hint: 'In 11 rate, da gennaio a novembre.',
    },
    {
      key: 'townAdvance',
      label: 'Comunale, acconto (€)',
      hint: 'In 9 rate, da marzo a novembre.',
    },
  ] as const;
  protected readonly opening = [
    { key: 'contributionBase', label: 'Imponibile dei contributi (€)' },
    { key: 'extraContribution', label: 'Contributo aggiuntivo 1% trattenuto (€)' },
    { key: 'taxable', label: 'Imponibile IRPEF (€)' },
    { key: 'taxPaid', label: 'IRPEF trattenuta (€)' },
    { key: 'exemptSum', label: 'Somma esente pagata (€)' },
    { key: 'bonus', label: 'Trattamento integrativo pagato (€)' },
    { key: 'days', label: 'Giorni di detrazione usati' },
    { key: 'severance', label: 'TFR maturato in quei mesi (€)' },
    { key: 'pension', label: 'Contributi al fondo pensione, senza TFR (€)' },
    { key: 'severanceFund', label: 'TFR accantonato fino al 31 dicembre prima (€)' },
  ] as const;
  protected readonly percents = [
    { key: 'employeePercent', label: 'Contributo del dipendente (%)' },
    { key: 'companyPercent', label: 'Contributo dell’azienda (%)' },
    { key: 'severancePercent', label: 'TFR al fondo (%)' },
  ] as const;
  protected readonly funds = signal<PensionFundResponse[]>([]);
  protected readonly profile = signal<PayProfileDto | null>(null);
  private readonly taxes = signal<LocalTaxResponse[]>([]);
  protected readonly regions = computed(() => this.names('REGION'));
  protected readonly towns = computed(() => this.names('TOWN'));
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const fail = (e: unknown) => this.error.set(problemMessage(e));
    this.api
      .payslipProfile({ employeeId: this.employeeId(), year: this.year() })
      .subscribe({ next: (profile) => this.profile.set(profile), error: fail });
    this.setup
      .payrollSetupLocalTaxes()
      .subscribe({ next: (taxes) => this.taxes.set(taxes), error: fail });
    this.pension.pensionFunds().subscribe({ next: (funds) => this.funds.set(funds), error: fail });
  }

  /** Scelto il fondo, le percentuali partono dalle sue e restano modificabili. */
  protected choose(profile: PayProfileDto, fundId: string): void {
    const fund = this.funds().find((f) => f.id === fundId);
    this.profile.set({
      ...profile,
      pension: fund && {
        fundId,
        from: profile.pension?.from ?? `${this.year()}-01-01`,
        until: profile.pension?.until ?? null,
        automatic: profile.pension?.automatic ?? false,
        employeePercent: fund.employeePercent,
        companyPercent: fund.companyPercent,
        severancePercent: fund.severancePercent,
      },
    });
  }

  protected save(profile: PayProfileDto): void {
    this.busy.set(true);
    this.error.set(null);
    const body = {
      ...profile,
      region: profile.region?.trim() || null,
      town: profile.town?.trim() || null,
      pension: profile.pension
        ? { ...profile.pension, until: profile.pension.until || null }
        : undefined,
    };
    this.api
      .payslipUpdateProfile({ employeeId: this.employeeId(), year: this.year(), body })
      .subscribe({
        next: () => this.saved.emit(),
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }

  private names(kind: LocalTaxResponse['kind']): string[] {
    return [
      ...new Set(
        this.taxes()
          .filter((t) => t.kind === kind)
          .map((t) => t.name),
      ),
    ];
  }
}
