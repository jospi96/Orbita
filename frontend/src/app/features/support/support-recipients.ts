import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { SupportSettingsResponse } from '@core/api/generated/models';
import { AssistenzaService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** A chi arrivano per email i messaggi dei clienti: un indirizzo scelto o gli amministratori. */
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
        <form class="row" (ngSubmit)="save()" #f="ngForm">
          <label class="field"
            >Email a cui arrivano le domande dei clienti
            <input name="email" type="email" email maxlength="200" [(ngModel)]="email" />
            <small>Vuoto: arrivano agli amministratori.</small>
          </label>
          <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
            Salva
          </button>
          <button class="btn btn--ghost" type="button" (click)="editing.set(false)">Annulla</button>
        </form>
      } @else {
        <p class="muted">
          @if (s.recipients.length) {
            Le domande dei clienti arrivano anche a {{ s.recipients.join(', ') }}.
          } @else {
            Le domande dei clienti non arrivano a nessun indirizzo email.
          }
          <button class="btn btn--small btn--ghost" type="button" (click)="edit(s)">Cambia</button>
        </p>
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
      flex: 0 1 24rem;
    }
  `,
})
export class SupportRecipients {
  private readonly api = inject(AssistenzaService);

  protected readonly settings = signal<SupportSettingsResponse | null>(null);
  protected readonly editing = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected email = '';

  constructor() {
    this.run(this.api.supportSettingsGet());
  }

  protected edit(settings: SupportSettingsResponse): void {
    this.email = settings.staffEmail ?? '';
    this.editing.set(true);
  }

  protected save(): void {
    const staffEmail = this.email.trim() || undefined;
    this.run(this.api.supportSettingsUpdate({ body: { staffEmail } }));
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
