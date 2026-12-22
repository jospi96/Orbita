import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ConsultingSettingsDto } from '@core/api/generated/models';
import { ConsulenzaImpostazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ActivitiesForm } from './activities-form';
import { optional } from './labels';
import { cleanVat, VatFields } from './vat-fields';

/** Valori proposti per le offerte nuove e testi del PDF. */
@Component({
  selector: 'app-consulting-settings-section',
  imports: [FormsModule, Alert, ActivitiesForm, VatFields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (saved()) {
        <app-alert tone="success">Impostazioni salvate.</app-alert>
      }
      @if (settings(); as s) {
        <form class="card stack" (ngSubmit)="save(s)" #f="ngForm">
          <div class="grid-2">
            <label class="field">
              Giorni di validità delle offerte
              <input
                name="offerValidDays"
                type="number"
                min="1"
                max="365"
                required
                [(ngModel)]="s.offerValidDays"
              />
            </label>
            <label class="field">
              Email che riceve le risposte dei clienti
              <input
                name="notificationEmail"
                type="email"
                email
                maxlength="254"
                placeholder="Vuoto: gli amministratori"
                [(ngModel)]="s.notificationEmail"
              />
            </label>
            <label class="field">
              Ore di una giornata venduta
              <input
                name="hoursPerDay"
                type="number"
                min="1"
                max="24"
                step="0.25"
                required
                [(ngModel)]="s.hoursPerDay"
              />
            </label>
            <label class="field">
              Avvisa quando il budget usato supera (%)
              <input
                name="budgetAlertPercent"
                type="number"
                min="1"
                max="100"
                required
                [(ngModel)]="s.budgetAlertPercent"
              />
            </label>
          </div>
          <app-vat-fields [value]="s.vat" label="IVA delle prestazioni (%)" />
          <label class="field">
            Intestazione del PDF
            <textarea
              name="letterhead"
              rows="4"
              maxlength="1000"
              placeholder="Indirizzo, partita IVA, telefono"
              [(ngModel)]="s.letterhead"
            ></textarea>
          </label>
          <label class="field">
            Condizioni proposte per le offerte nuove
            <textarea
              name="offerTerms"
              rows="6"
              maxlength="4000"
              [(ngModel)]="s.offerTerms"
            ></textarea>
          </label>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Salva
            </button>
          </div>
        </form>
        <app-activities-form />
      }
    </div>
  `,
})
export class ConsultingSettingsSection {
  private readonly api = inject(ConsulenzaImpostazioniService);

  protected readonly settings = signal<ConsultingSettingsDto | null>(null);
  protected readonly saved = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.consultingSettingsSettings().subscribe({
      next: (s) => this.settings.set(s),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(settings: ConsultingSettingsDto): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    const body: ConsultingSettingsDto = {
      offerValidDays: settings.offerValidDays,
      letterhead: optional(settings.letterhead) ?? null,
      offerTerms: optional(settings.offerTerms) ?? null,
      notificationEmail: optional(settings.notificationEmail) ?? null,
      hoursPerDay: settings.hoursPerDay,
      budgetAlertPercent: settings.budgetAlertPercent,
      vat: cleanVat(settings.vat),
    };
    this.api.consultingSettingsUpdateSettings({ body }).subscribe({
      next: (s) => {
        this.busy.set(false);
        this.settings.set(s);
        this.saved.set(true);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
