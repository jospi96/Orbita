import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExpenseSettingsDto } from '@core/api/generated/models';
import { PersonaleNoteSpeseService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Quanto rimborsa l'azienda per chilometri e trasferte, e fino a dove il rimborso è esente. */
@Component({
  selector: 'app-expense-rules-form',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (saved()) {
        <app-alert tone="success">Regole salvate: valgono per le note scritte da ora.</app-alert>
      }
      @if (settings(); as s) {
        <form class="card stack" #f="ngForm" (ngSubmit)="save(s)">
          <h2>Regole dei rimborsi</h2>
          <div class="grid-2">
            <label class="field">
              Rimborso per chilometro con l’auto propria (€)
              <input
                name="mileageRate"
                type="number"
                min="0.01"
                max="99"
                step="0.0001"
                [(ngModel)]="s.mileageRate"
              />
              <small>Dalle tabelle ACI. Se manca, l’auto propria non si può scegliere.</small>
            </label>
            <label class="check">
              <input name="receiptsRequired" type="checkbox" [(ngModel)]="s.receiptsRequired" />
              Ricevuta obbligatoria per ogni spesa
            </label>
            @for (a of amounts; track a.key) {
              <label class="field">
                {{ a.label }}
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  required
                  [name]="a.key"
                  [(ngModel)]="s[a.key]"
                />
              </label>
            }
          </div>
          <p class="muted">
            Sopra il limite esente l’indennità è tassata come stipendio. Il limite scende di un
            terzo se rimborsi il vitto o l’alloggio, di due terzi se li rimborsi entrambi.
          </p>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Salva
            </button>
          </div>
        </form>
      }
    </div>
  `,
  styles: `
    h2,
    p {
      margin: 0;
    }
  `,
})
export class ExpenseRulesForm {
  private readonly api = inject(PersonaleNoteSpeseService);

  protected readonly amounts = [
    { key: 'allowanceItaly', label: 'Indennità al giorno in Italia (€)' },
    { key: 'exemptItaly', label: 'Limite esente al giorno in Italia (€)' },
    { key: 'allowanceAbroad', label: 'Indennità al giorno all’estero (€)' },
    { key: 'exemptAbroad', label: 'Limite esente al giorno all’estero (€)' },
  ] as const;
  protected readonly settings = signal<ExpenseSettingsDto | null>(null);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.expenseSettings().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(body: ExpenseSettingsDto): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    this.api.expenseUpdateSettings({ body }).subscribe({
      next: () => {
        this.busy.set(false);
        this.saved.set(true);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
