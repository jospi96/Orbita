import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CostSettingsDto } from '@core/api/generated/models';
import { PersonaleStipendiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Percentuali e ore con cui l'azienda stima il costo del lavoro. */
@Component({
  selector: 'app-cost-settings-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (saved()) {
        <app-alert tone="success">Parametri salvati.</app-alert>
      }
      @if (settings(); as s) {
        <form class="card stack" (ngSubmit)="save(s)" #f="ngForm">
          <p class="muted">
            Servono a stimare il costo orario di ogni dipendente. La percentuale dei contributi
            dipende da settore e dimensione dell’azienda: chiedila a chi fa le paghe.
          </p>
          <div class="grid-2">
            <label class="field">
              Contributi a carico dell’azienda (%)
              <input
                name="contributionPercent"
                type="number"
                min="0"
                max="100"
                step="0.01"
                required
                [(ngModel)]="s.contributionPercent"
              />
            </label>
            <label class="field">
              Divisore del TFR
              <input
                name="severanceDivisor"
                type="number"
                min="1"
                max="100"
                step="0.01"
                required
                [(ngModel)]="s.severanceDivisor"
              />
            </label>
            <label class="field">
              Ore di festività in giorni lavorativi, all’anno
              <input
                name="holidayHours"
                type="number"
                min="0"
                max="400"
                step="0.5"
                required
                [(ngModel)]="s.holidayHours"
              />
            </label>
          </div>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Salva
            </button>
          </div>
        </form>
      }
    </div>
  `,
})
export class CostSettingsSection {
  private readonly api = inject(PersonaleStipendiService);

  protected readonly settings = signal<CostSettingsDto | null>(null);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.paySettings().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(body: CostSettingsDto): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    this.api.payUpdateSettings({ body }).subscribe({
      next: (settings) => {
        this.busy.set(false);
        this.saved.set(true);
        this.settings.set(settings);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
