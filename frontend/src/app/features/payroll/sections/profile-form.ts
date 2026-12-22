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
import { LocalTaxResponse, PayProfileDto } from '@core/api/generated/models';
import { CedoliniRegoleService, CedoliniService } from '@core/api/generated/services';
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
                  [name]="d.key"
                  [(ngModel)]="p.dues[d.key]"
                />
                <small>{{ d.hint }}</small>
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
    fieldset {
      margin: 0;
      padding: 0.75rem 1rem 1rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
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
  }

  protected save(profile: PayProfileDto): void {
    this.busy.set(true);
    this.error.set(null);
    const body = {
      ...profile,
      region: profile.region?.trim() || null,
      town: profile.town?.trim() || null,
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
