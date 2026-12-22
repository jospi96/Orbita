import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PayrollSettingsDto } from '@core/api/generated/models';
import { ChiusuraCedoliniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Dati dell'azienda scritti sui cedolini e mese da cui sono ufficiali. */
@Component({
  selector: 'app-company-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (saved()) {
      <app-alert tone="success">Dati salvati.</app-alert>
    }
    @if (settings(); as s) {
      <form class="card stack" #f="ngForm" (ngSubmit)="save(s)">
        <h2>Inizio ufficiale</h2>
        <p class="muted">
          Fino al mese prima i cedolini sono di prova. Prima di scegliere il mese confronta almeno
          tre mesi di prova con le paghe attuali e fai verificare le regole a un consulente del
          lavoro. Vale per i mesi che si chiudono da adesso.
        </p>
        <label class="field month">
          Primo mese ufficiale
          <input
            type="month"
            name="officialFrom"
            [ngModel]="s.officialFrom?.slice(0, 7) ?? ''"
            (ngModelChange)="s.officialFrom = $event ? $event + '-01' : null"
          />
          <small>Vuoto: solo prove.</small>
        </label>
        <h2>Dati dell’azienda</h2>
        <div class="grid-2">
          @for (c of fields; track c.key) {
            <label class="field">
              {{ c.label }}
              <input [name]="c.key" [maxlength]="c.max" [(ngModel)]="s[c.key]" />
              @if (c.hint) {
                <small>{{ c.hint }}</small>
              }
            </label>
          }
        </div>
        <div class="row">
          <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
            Salva
          </button>
        </div>
      </form>
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: 1rem;
    }
    p,
    h2 {
      margin: 0;
    }
    .month {
      max-width: 14rem;
    }
  `,
})
export class CompanySection {
  private readonly api = inject(ChiusuraCedoliniService);

  protected readonly fields = [
    { key: 'companyName', label: 'Ragione sociale', max: 200, hint: '' },
    { key: 'companyTaxCode', label: 'Codice fiscale dell’azienda', max: 30, hint: '' },
    { key: 'companyAddress', label: 'Sede', max: 300, hint: '' },
    { key: 'inpsNumber', label: 'Matricola INPS', max: 50, hint: '' },
    { key: 'inailNumber', label: 'Posizione INAIL', max: 50, hint: '' },
    {
      key: 'inailAuthorization',
      label: 'Autorizzazione INAIL del Libro unico',
      max: 100,
      hint: 'Serve per stamparlo e numerarne i fogli.',
    },
  ] as const;
  protected readonly settings = signal<PayrollSettingsDto | null>(null);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.payrollMonthSettings().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(settings: PayrollSettingsDto): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    const body = { ...settings };
    for (const { key } of this.fields) {
      body[key] = settings[key]?.trim() || null;
    }
    this.api.payrollMonthUpdateSettings({ body }).subscribe({
      next: (stored) => {
        this.busy.set(false);
        this.saved.set(true);
        this.settings.set(stored);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
