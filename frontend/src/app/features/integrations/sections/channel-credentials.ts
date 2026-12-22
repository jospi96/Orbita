import {
  ChangeDetectionStrategy,
  Component,
  inject,
  input,
  OnInit,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExtensionResponse } from '@core/api/generated/models';
import { EstensioniService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Attiva un canale con le credenziali dell'azienda. I segreti salvati non tornano mai dal server. */
@Component({
  selector: 'app-channel-credentials',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (!allowed) {
      <p class="muted">Per collegare un canale serve il permesso di gestire le estensioni.</p>
    }
    @if (extension(); as x) {
      <form class="stack" (ngSubmit)="save(x, true)">
        @for (s of x.settings; track s.key) {
          <label class="field"
            >{{ s.label }}{{ s.required ? ' *' : '' }}
            <input
              [name]="s.key"
              [type]="s.secret ? 'password' : 'text'"
              autocomplete="off"
              [placeholder]="
                s.secret && s.configured ? 'Salvato: lascia vuoto per non cambiarlo' : ''
              "
              [(ngModel)]="values[s.key]"
            />
          </label>
        } @empty {
          <p class="muted">Non servono credenziali: attivalo e scegli i prodotti.</p>
        }
        @if (x.enabled) {
          <p class="muted">
            Prima di disattivarlo togli i prodotti da pubblicare: così gli annunci si chiudono.
          </p>
        }
        <div class="actions">
          @if (!x.enabled || x.settings.length) {
            <button class="btn btn--primary" type="submit" [disabled]="busy()">
              {{ x.enabled ? 'Salva' : 'Attiva' }}
            </button>
          }
          @if (x.enabled) {
            <button
              class="btn btn--danger"
              type="button"
              [disabled]="busy()"
              (click)="save(x, false)"
            >
              Disattiva
            </button>
          }
        </div>
      </form>
    }
  `,
  styles: `
    p {
      margin: 0;
    }
  `,
})
export class ChannelCredentials implements OnInit {
  private readonly api = inject(EstensioniService);

  readonly code = input.required<string>();
  readonly saved = output();

  protected readonly allowed = inject(AuthSession).can('EXTENSIONS_MANAGE');
  protected readonly extension = signal<ExtensionResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected values: Record<string, string> = {};

  ngOnInit(): void {
    if (!this.allowed) {
      return;
    }
    this.api.extensionList({ type: 'MARKETPLACE' }).subscribe({
      next: (list) => {
        const extension = list.find((x) => x.code === this.code()) ?? null;
        for (const s of extension?.settings ?? []) {
          this.values[s.key] = s.value ?? '';
        }
        this.extension.set(extension);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(extension: ExtensionResponse, enabled: boolean): void {
    this.busy.set(true);
    this.error.set(null);
    this.api
      .extensionUpdate({ code: extension.code, body: { enabled, settings: this.values } })
      .subscribe({
        next: () => this.saved.emit(),
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }
}
