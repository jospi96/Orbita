import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MarketingSettingsDto } from '@core/api/generated/models';
import { MarketingService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Attiva la newsletter e i promemoria dei carrelli e sceglie quando mandarli. */
@Component({
  selector: 'app-marketing-settings-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (settings(); as s) {
      <form class="card stack" (ngSubmit)="save(s)" #f="ngForm">
        <h2>Newsletter</h2>
        <label class="check"
          ><input name="newsletter" type="checkbox" [(ngModel)]="s.newsletterEnabled" /> Mostra il
          modulo di iscrizione nel negozio</label
        >
        <p class="muted">
          Chi si iscrive riceve un'email di conferma. Ogni newsletter contiene il link per
          disiscriversi.
        </p>
        <h2>Carrelli abbandonati</h2>
        <label class="check"
          ><input name="recovery" type="checkbox" [(ngModel)]="s.cartRecoveryEnabled" /> Ricorda via
          email i carrelli lasciati a metà</label
        >
        <p class="muted">
          L'email va ai clienti con un account verificato e agli ospiti che al checkout spuntano la
          casella del promemoria. Prima di attivarla fai controllare l'informativa privacy del
          negozio.
        </p>
        @if (s.cartRecoveryEnabled) {
          <div class="row">
            <label class="field"
              >Primo promemoria, ore dopo
              <input
                name="first"
                type="number"
                min="1"
                max="72"
                required
                [(ngModel)]="s.firstReminderHours"
              />
            </label>
            <label class="field"
              >Secondo promemoria, ore dopo (vuoto: non si manda)
              <input
                name="second"
                type="number"
                min="2"
                max="240"
                [(ngModel)]="s.secondReminderHours"
              />
            </label>
            @if (s.secondReminderHours) {
              <label class="field"
                >Codice sconto nel secondo (facoltativo)
                <input name="code" maxlength="50" [(ngModel)]="s.secondReminderCode" />
              </label>
            }
          </div>
        }
        @if (saved()) {
          <app-alert tone="success">Impostazioni salvate.</app-alert>
        }
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
            Salva
          </button>
        </div>
      </form>
    }
  `,
})
export class MarketingSettingsSection implements OnInit {
  private readonly api = inject(MarketingService);

  protected readonly settings = signal<MarketingSettingsDto | null>(null);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.api.marketingSettings().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(settings: MarketingSettingsDto): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    const body = {
      ...settings,
      secondReminderHours: settings.secondReminderHours || null,
      secondReminderCode: settings.secondReminderCode?.trim() || null,
    };
    this.api.marketingUpdateSettings({ body }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.saved.set(true);
        this.settings.set(updated);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
