import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BillingSettingsDto } from '@core/api/generated/models';
import { FatturazioneImpostazioniService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { billsServicesOnly } from '@core/auth/home-path';
import { problemMessage } from '@core/errors/problem-message';
import { ExtensionsSection } from '@shared/components/extensions-section/extensions-section';
import { Alert } from '@shared/ui/alert/alert';

const REGIMES: readonly { code: string; label: string }[] = [
  { code: 'RF01', label: 'Ordinario (RF01)' },
  { code: 'RF19', label: 'Forfettario (RF19)' },
  { code: 'RF02', label: 'Contribuenti minimi (RF02)' },
  { code: 'RF04', label: 'Agricoltura e pesca (RF04)' },
  { code: 'RF11', label: 'Agenzie di viaggi (RF11)' },
  { code: 'RF14', label: "Beni usati, oggetti d'arte (RF14)" },
  { code: 'RF17', label: 'IVA per cassa (RF17)' },
  { code: 'RF18', label: 'Altro (RF18)' },
];

function emptySettings(): BillingSettingsDto {
  return {
    seller: {
      name: '',
      vatId: '',
      taxCode: null,
      regime: 'RF01',
      line: '',
      postalCode: '',
      city: '',
      province: '',
      reaOffice: null,
      reaNumber: null,
    },
    receiptsEnabled: true,
    autoSend: true,
    stampDuty: true,
    zeroRateNature: 'N2.2',
    zeroRateNote: null,
    iban: null,
  };
}

/** Dati fiscali dell'azienda e regole di emissione. Salvarli la prima volta attiva la fatturazione. */
@Component({
  selector: 'app-billing-settings-section',
  imports: [FormsModule, Alert, ExtensionsSection],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (settings(); as s) {
      <form class="card stack" (ngSubmit)="save(s)">
        <h2>Dati dell'azienda</h2>
        <label class="field"
          >Ragione sociale <input name="name" required maxlength="80" [(ngModel)]="s.seller.name"
        /></label>
        <div class="row">
          <label class="field"
            >Partita IVA <input name="vatId" required maxlength="20" [(ngModel)]="s.seller.vatId"
          /></label>
          <label class="field"
            >Codice fiscale, se diverso
            <input name="taxCode" maxlength="20" [(ngModel)]="s.seller.taxCode"
          /></label>
          <label class="field"
            >Regime fiscale
            <select name="regime" [(ngModel)]="s.seller.regime">
              @for (r of regimes; track r.code) {
                <option [value]="r.code">{{ r.label }}</option>
              }
            </select>
          </label>
        </div>
        <label class="field"
          >Indirizzo della sede
          <input name="line" required maxlength="60" [(ngModel)]="s.seller.line"
        /></label>
        <div class="row">
          <label class="field"
            >CAP
            <input name="postalCode" required pattern="[0-9]{5}" [(ngModel)]="s.seller.postalCode"
          /></label>
          <label class="field"
            >Città <input name="city" required maxlength="60" [(ngModel)]="s.seller.city"
          /></label>
          <label class="field"
            >Provincia (sigla)
            <input name="province" required maxlength="2" [(ngModel)]="s.seller.province"
          /></label>
        </div>
        <div class="row">
          <label class="field"
            >Ufficio REA (sigla)
            <input name="reaOffice" maxlength="2" [(ngModel)]="s.seller.reaOffice"
          /></label>
          <label class="field"
            >Numero REA <input name="reaNumber" maxlength="20" [(ngModel)]="s.seller.reaNumber"
          /></label>
        </div>

        <label class="field"
          >IBAN per i bonifici, scritto nelle fatture con scadenza
          <input
            name="iban"
            maxlength="42"
            placeholder="IT60X0542811101000000123456"
            [(ngModel)]="s.iban"
        /></label>

        <h2>Regole</h2>
        @if (servicesOnly) {
          <p class="muted">
            L’IVA delle prestazioni si imposta in Consulenza. Verifica queste regole con il tuo
            commercialista.
          </p>
        } @else {
          <p class="muted">
            Chi al checkout chiede la fattura la riceve sempre. Verifica queste regole con il tuo
            commercialista.
          </p>
          <label class="check">
            <input type="checkbox" name="receipts" [(ngModel)]="s.receiptsEnabled" />
            Le altre vendite vanno nel registro dei corrispettivi
          </label>
        }
        <label class="check">
          <input type="checkbox" name="autoSend" [(ngModel)]="s.autoSend" />
          Invia da solo le fatture allo SDI con l'intermediario attivo
        </label>
        <label class="check">
          <input type="checkbox" name="stampDuty" [(ngModel)]="s.stampDuty" />
          Indica il bollo da 2 euro sui documenti senza IVA oltre 77,47 euro
        </label>
        @if (!servicesOnly) {
          <div class="row">
            <label class="field"
              >Codice natura dei prodotti con IVA a zero
              <input
                name="zeroRateNature"
                required
                pattern="N[1-7](\\.[1-9])?"
                [(ngModel)]="s.zeroRateNature"
            /></label>
            <label class="field"
              >Riferimento normativo
              <input name="zeroRateNote" maxlength="100" [(ngModel)]="s.zeroRateNote"
            /></label>
          </div>
        }
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
          @if (saved()) {
            <span role="status">Salvato.</span>
          }
        </div>
        <p class="muted">
          Intermediario per lo SDI:
          {{
            provider() ?? (servicesOnly ? 'nessuno' : 'nessuno, si attiva in Catalogo, Estensioni')
          }}.
        </p>
      </form>
      @if (servicesOnly) {
        <h2 class="sdi">Invio allo SDI</h2>
        <app-extensions-section [eInvoicing]="true" />
      }
    }
  `,
  styles: `
    .sdi {
      margin: 1.5rem 0 0.75rem;
    }
  `,
})
export class BillingSettingsSection implements OnInit {
  private readonly api = inject(FatturazioneImpostazioniService);

  protected readonly servicesOnly = billsServicesOnly(inject(AuthSession));
  protected readonly settings = signal<BillingSettingsDto | null>(null);
  protected readonly provider = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly regimes = REGIMES;

  ngOnInit(): void {
    this.api.billingSettingsSettings().subscribe({
      next: (response) => {
        this.provider.set(response.provider);
        this.settings.set(response.settings ?? emptySettings());
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected save(settings: BillingSettingsDto): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    const { seller } = settings;
    const body: BillingSettingsDto = {
      ...settings,
      zeroRateNote: settings.zeroRateNote || null,
      iban: settings.iban || null,
      seller: {
        ...seller,
        province: seller.province.toUpperCase(),
        taxCode: seller.taxCode || null,
        reaOffice: seller.reaOffice?.toUpperCase() || null,
        reaNumber: seller.reaNumber || null,
      },
    };
    this.api.billingSettingsUpdate({ body }).subscribe({
      next: (response) => {
        this.busy.set(false);
        this.saved.set(true);
        this.settings.set(response.settings ?? settings);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private fail(e: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(e));
  }
}
