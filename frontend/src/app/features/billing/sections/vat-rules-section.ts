import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { VatRuleDto } from '@core/api/generated/models';
import { NegozioOnlineEvasioneEResiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { EU_STANDARD_RATES } from './eu-vat-rates';

const INTRA_EU_NOTE = 'Non imponibile art. 41 DL 331/93';
const EXPORT_NOTE = 'Non imponibile art. 8 DPR 633/72';

function euRule(country: string): VatRuleDto {
  return {
    country,
    consumerTreatment: 'DESTINATION',
    standardRate: EU_STANDARD_RATES[country] ?? null,
    reducedRate: null,
    consumerNature: 'N3.2',
    consumerNote: null,
    businessTreatment: 'EXEMPT',
    businessNature: 'N3.2',
    businessNote: INTRA_EU_NOTE,
  };
}

function exportRule(): VatRuleDto {
  return {
    country: null,
    consumerTreatment: 'EXEMPT',
    standardRate: null,
    reducedRate: null,
    consumerNature: 'N3.1',
    consumerNote: EXPORT_NOTE,
    businessTreatment: 'EXEMPT',
    businessNature: 'N3.1',
    businessNote: EXPORT_NOTE,
  };
}

/** IVA delle vendite all'estero: una regola per paese e una per tutti gli altri. */
@Component({
  selector: 'app-vat-rules-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="card stack" (ngSubmit)="save()">
      <h2>IVA per paese di destinazione</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <p>
        Senza una regola vale l'IVA italiana. Il prezzo che paga il cliente non cambia mai: cambia
        quanta parte del prezzo è IVA. I paesi in cui vendi si scelgono in Negozio online,
        Spedizioni.
      </p>
      <p class="muted">
        L'IVA del paese di destinazione serve a chi ha aderito al regime OSS. Conferma regole e
        aliquote con il tuo commercialista.
      </p>
      <div class="actions">
        <button class="btn btn--ghost" type="button" (click)="addEu()">
          Aggiungi i paesi UE con OSS
        </button>
        <button class="btn btn--ghost" type="button" (click)="addOthers()">
          Aggiungi "tutti gli altri paesi"
        </button>
        <button class="btn btn--ghost" type="button" (click)="addCountry()">
          Aggiungi un paese
        </button>
      </div>
      @for (r of rules(); track r; let i = $index) {
        <fieldset class="stack rule">
          <legend>{{ title(r) }}</legend>
          <div class="row">
            @if (r.country !== null) {
              <label class="field"
                >Paese (due lettere)
                <input
                  [name]="'country' + i"
                  required
                  minlength="2"
                  maxlength="2"
                  [(ngModel)]="r.country"
              /></label>
            }
            <label class="field"
              >Ai privati
              <select [name]="'consumer' + i" [(ngModel)]="r.consumerTreatment">
                <option value="DOMESTIC">IVA italiana</option>
                <option value="DESTINATION">IVA del paese (OSS)</option>
                <option value="EXEMPT">Senza IVA</option>
              </select>
            </label>
            @if (r.consumerTreatment === 'DESTINATION') {
              <label class="field"
                >Aliquota ordinaria %
                <input
                  [name]="'standard' + i"
                  type="number"
                  step="0.1"
                  min="0"
                  max="50"
                  required
                  [(ngModel)]="r.standardRate"
              /></label>
              <label class="field"
                >Aliquota ridotta %
                <input
                  [name]="'reduced' + i"
                  type="number"
                  step="0.1"
                  min="0"
                  max="50"
                  [(ngModel)]="r.reducedRate"
              /></label>
            }
            @if (r.consumerTreatment !== 'DOMESTIC') {
              <label class="field"
                >Codice natura
                <input [name]="'consumerNature' + i" maxlength="4" [(ngModel)]="r.consumerNature"
              /></label>
            }
          </div>
          <div class="row">
            <label class="field"
              >Alle aziende del paese
              <select [name]="'business' + i" [(ngModel)]="r.businessTreatment">
                <option value="DOMESTIC">IVA italiana</option>
                <option value="EXEMPT">Senza IVA</option>
              </select>
            </label>
            @if (r.businessTreatment === 'EXEMPT') {
              <label class="field"
                >Codice natura
                <input [name]="'businessNature' + i" maxlength="4" [(ngModel)]="r.businessNature"
              /></label>
              <label class="field"
                >Riferimento normativo
                <input [name]="'businessNote' + i" maxlength="100" [(ngModel)]="r.businessNote"
              /></label>
            }
            <button class="btn btn--ghost btn--small" type="button" (click)="remove(r)">
              Togli
            </button>
          </div>
        </fieldset>
      } @empty {
        <p>Nessuna regola: tutte le vendite hanno l'IVA italiana.</p>
      }
      <p class="muted">
        L'aliquota ridotta si usa per i prodotti che in Italia hanno un'aliquota ridotta; se è vuota
        vale quella ordinaria. Un'azienda estera è riconosciuta dal prefisso della sua partita IVA,
        che va controllata sul sito VIES.
      </p>
      <div class="actions">
        <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
        @if (saved()) {
          <span role="status">Salvato.</span>
        }
      </div>
    </form>
  `,
  styles: `
    .rule {
      border: 1px solid color-mix(in srgb, var(--color-text) 15%, transparent);
      border-radius: var(--radius, 8px);
      padding: 0.75rem;
    }
    .rule .row {
      align-items: end;
    }
    legend {
      font-weight: 600;
    }
  `,
})
export class VatRulesSection implements OnInit {
  private readonly api = inject(NegozioOnlineEvasioneEResiService);
  private readonly countries = new Intl.DisplayNames(['it'], { type: 'region' });

  protected readonly rules = signal<VatRuleDto[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);

  ngOnInit(): void {
    this.api.shopFulfillmentVatRules().subscribe({
      next: (rules) => this.rules.set(rules),
      error: (e: unknown) => this.fail(e),
    });
  }

  protected title(rule: VatRuleDto): string {
    if (rule.country === null) {
      return 'Tutti gli altri paesi';
    }
    return /^[A-Za-z]{2}$/.test(rule.country)
      ? (this.countries.of(rule.country.toUpperCase()) ?? rule.country)
      : 'Nuovo paese';
  }

  /** Aggiunge i paesi UE che mancano, senza toccare quelli già presenti. */
  protected addEu(): void {
    const present = new Set(this.rules().map((r) => r.country));
    const missing = Object.keys(EU_STANDARD_RATES).filter((code) => !present.has(code));
    this.rules.update((rules) => [...rules, ...missing.map(euRule)]);
  }

  protected addOthers(): void {
    if (!this.rules().some((r) => r.country === null)) {
      this.rules.update((rules) => [...rules, exportRule()]);
    }
  }

  protected addCountry(): void {
    this.rules.update((rules) => [...rules, euRule('')]);
  }

  protected remove(rule: VatRuleDto): void {
    this.rules.update((rules) => rules.filter((r) => r !== rule));
  }

  protected save(): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    const body = this.rules().map((r) => ({
      ...r,
      country: r.country?.toUpperCase() ?? null,
      consumerNature: r.consumerNature || null,
      consumerNote: r.consumerNote || null,
      businessNature: r.businessNature || null,
      businessNote: r.businessNote || null,
    }));
    this.api.shopFulfillmentUpdateVatRules({ body }).subscribe({
      next: (rules) => {
        this.busy.set(false);
        this.saved.set(true);
        this.rules.set(rules);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private fail(e: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(e));
  }
}
