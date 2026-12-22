import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PlatformSettingsResponse } from '@core/api/generated/models';
import { ImpostazioniPiattaformaService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

type NumberKey =
  | 'rejectionWindowMinutes'
  | 'minBookingNoticeMinutes'
  | 'minCancellationNoticeHours'
  | 'reconfirmationDaysBefore';
type ChannelKey = 'emailEnabled' | 'telegramEnabled' | 'whatsappEnabled' | 'smsEnabled';

/** Parametri globali: canali di notifica e regole di prenotazione predefinite. */
@Component({
  selector: 'app-parameters-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (form(); as f) {
      <form class="stack" (ngSubmit)="save(f)">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (notice(); as message) {
          <app-alert tone="success">{{ message }}</app-alert>
        }
        <div class="grid-2">
          <fieldset class="card stack">
            <legend>Canali di notifica</legend>
            @for (c of channels; track c.key) {
              <label class="check">
                <input type="checkbox" [name]="c.key" [(ngModel)]="f[c.key]" />
                {{ c.label }}
              </label>
            }
            <small class="muted">Un canale spento non invia messaggi a nessun salone.</small>
          </fieldset>
          <fieldset class="card stack">
            <legend>Regole di prenotazione predefinite</legend>
            @for (n of numbers; track n.key) {
              <label class="field">
                {{ n.label }}
                <input
                  type="number"
                  required
                  [name]="n.key"
                  [min]="n.min"
                  [max]="n.max"
                  [(ngModel)]="f[n.key]"
                />
                <small>{{ n.hint }}</small>
              </label>
            }
          </fieldset>
        </div>
        <div class="row">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">
            Salva parametri
          </button>
        </div>
      </form>
    } @else if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
  `,
})
export class ParametersSection {
  private readonly api = inject(ImpostazioniPiattaformaService);

  protected readonly channels: readonly { key: ChannelKey; label: string }[] = [
    { key: 'emailEnabled', label: 'Email' },
    { key: 'telegramEnabled', label: 'Telegram' },
    { key: 'whatsappEnabled', label: 'WhatsApp' },
    { key: 'smsEnabled', label: 'SMS' },
  ];
  protected readonly numbers: readonly {
    key: NumberKey;
    label: string;
    hint: string;
    min: number;
    max: number;
  }[] = [
    {
      key: 'rejectionWindowMinutes',
      label: 'Finestra di rifiuto (minuti)',
      hint: "Tempo in cui il salone puo' rifiutare una prenotazione online.",
      min: 0,
      max: 1440,
    },
    {
      key: 'minBookingNoticeMinutes',
      label: 'Preavviso minimo di prenotazione (minuti)',
      hint: "Gli orari piu' vicini non vengono proposti.",
      min: 0,
      max: 10080,
    },
    {
      key: 'minCancellationNoticeHours',
      label: 'Preavviso minimo di disdetta (ore)',
      hint: "Oltre questo limite il cliente non puo' disdire online.",
      min: 0,
      max: 720,
    },
    {
      key: 'reconfirmationDaysBefore',
      label: 'Richiesta di conferma (giorni prima)',
      hint: "Quando chiedere al cliente di confermare l'appuntamento.",
      min: 0,
      max: 30,
    },
  ];

  protected readonly form = signal<PlatformSettingsResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.api.platformSettingsGet().subscribe({
      next: (settings) => this.form.set({ ...settings }),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(values: PlatformSettingsResponse): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    this.api.platformSettingsUpdate({ body: values }).subscribe({
      next: (saved) => {
        this.busy.set(false);
        this.form.set({ ...saved });
        this.notice.set('Parametri salvati.');
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
