import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { IntegrationSettingsDto } from '@core/api/generated/models';
import { IntegrazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Accende o spegne l'API pubblica o i webhook, senza toccare l'altro interruttore. */
@Component({
  selector: 'app-integration-switch',
  imports: [Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (settings(); as s) {
      <div class="card switch">
        <div>
          <h2>{{ label() }}</h2>
          <p class="muted">{{ help() }}</p>
        </div>
        <span class="badge" [class.badge--success]="s[field()]">{{
          s[field()] ? 'Attivo' : 'Non attivo'
        }}</span>
        <button
          class="btn"
          [class.btn--primary]="!s[field()]"
          [class.btn--ghost]="s[field()]"
          type="button"
          [disabled]="busy()"
          (click)="toggle(s)"
        >
          {{ s[field()] ? 'Spegni' : 'Accendi' }}
        </button>
      </div>
    }
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
  `,
  styles: `
    .switch {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 1rem;
    }
    .switch div {
      flex: 1 1 20rem;
    }
    p {
      margin: 0.25rem 0 0;
    }
  `,
})
export class IntegrationSwitch {
  private readonly api = inject(IntegrazioniService);

  readonly field = input.required<'apiEnabled' | 'webhooksEnabled'>();
  readonly label = input.required<string>();
  readonly help = input.required<string>();

  protected readonly settings = signal<Required<IntegrationSettingsDto> | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.integrationSettings().subscribe({
      next: (settings) => this.show(settings),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected toggle(settings: Required<IntegrationSettingsDto>): void {
    this.busy.set(true);
    this.error.set(null);
    const body = { ...settings, [this.field()]: !settings[this.field()] };
    this.api.integrationUpdateSettings({ body }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.show(updated);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private show(settings: IntegrationSettingsDto): void {
    this.settings.set({
      apiEnabled: !!settings.apiEnabled,
      webhooksEnabled: !!settings.webhooksEnabled,
    });
  }
}
