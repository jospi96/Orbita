import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { AssistantCheckResponse, SupportSettingsResponse } from '@core/api/generated/models';
import { AssistenzaService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** A chi arrivano per email i messaggi dei clienti e se risponde l'assistente automatico. */
@Component({
  selector: 'app-support-recipients',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (settings(); as s) {
      @if (editing()) {
        <form class="card stack" (ngSubmit)="save()" #f="ngForm">
          <label class="field"
            >Email a cui arrivano le domande dei clienti
            <input name="email" type="email" email maxlength="200" [(ngModel)]="email" />
            <small>Vuoto: arrivano agli amministratori.</small>
          </label>
          <label class="check">
            <input name="assistant" type="checkbox" [(ngModel)]="assistantEnabled" />
            Un assistente automatico risponde alle domande standard
          </label>
          <label class="field notes"
            >Informazioni per l'assistente
            <textarea
              name="notes"
              rows="4"
              maxlength="3000"
              placeholder="Es. parcheggio gratuito nel cortile; accettiamo carte e Satispay"
              [(ngModel)]="assistantNotes"
            ></textarea>
            <small
              >Conosce già sedi, orari, servizi, spedizioni e resi. Scrivi solo cose che possono
              leggere tutti.</small
            >
          </label>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
              Salva
            </button>
            <button class="btn btn--ghost" type="button" (click)="editing.set(false)">
              Annulla
            </button>
          </div>
        </form>
      } @else {
        <p class="muted">
          @if (s.recipients.length) {
            Le domande dei clienti arrivano anche a {{ s.recipients.join(', ') }}.
          } @else {
            Le domande dei clienti non arrivano a nessun indirizzo email.
          }
          @if (!s.assistantAvailable) {
            Le risposte automatiche non sono ancora configurate sul server.
          } @else if (s.assistantEnabled) {
            Alle domande standard risponde l'assistente automatico.
          } @else {
            Le risposte automatiche sono spente.
          }
          <button class="btn btn--small btn--ghost" type="button" (click)="edit(s)">Cambia</button>
          <button
            class="btn btn--small btn--ghost"
            type="button"
            [disabled]="busy()"
            (click)="check()"
          >
            Prova l'assistente
          </button>
        </p>
        @if (checked(); as result) {
          <app-alert [tone]="result.problem ? 'error' : 'success'">{{
            result.problem ?? "L'assistente automatico risponde."
          }}</app-alert>
        }
      }
    }
  `,
  styles: `
    :host {
      display: block;
      margin-bottom: 1rem;
    }
    p {
      margin: 0;
    }
    .field {
      max-width: 24rem;
    }
    .notes {
      max-width: 40rem;
    }
  `,
})
export class SupportRecipients {
  private readonly api = inject(AssistenzaService);

  protected readonly settings = signal<SupportSettingsResponse | null>(null);
  protected readonly editing = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly checked = signal<AssistantCheckResponse | null>(null);
  protected email = '';
  protected assistantEnabled = true;
  protected assistantNotes = '';

  constructor() {
    this.run(this.api.supportSettingsGet());
  }

  protected edit(settings: SupportSettingsResponse): void {
    this.email = settings.staffEmail ?? '';
    this.assistantEnabled = settings.assistantEnabled;
    this.assistantNotes = settings.assistantNotes ?? '';
    this.editing.set(true);
  }

  protected check(): void {
    this.busy.set(true);
    this.error.set(null);
    this.checked.set(null);
    this.api.supportSettingsCheckAssistant().subscribe({
      next: (result) => {
        this.busy.set(false);
        this.checked.set(result);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  protected save(): void {
    const staffEmail = this.email.trim() || undefined;
    const { assistantEnabled, assistantNotes } = this;
    const body = { staffEmail, assistantEnabled, assistantNotes };
    this.run(this.api.supportSettingsUpdate({ body }));
  }

  private run(request: Observable<SupportSettingsResponse>): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (settings) => {
        this.busy.set(false);
        this.settings.set(settings);
        this.editing.set(false);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
