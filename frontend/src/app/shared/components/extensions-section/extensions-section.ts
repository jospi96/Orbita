import { ChangeDetectionStrategy, Component, inject, input, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExtensionResponse } from '@core/api/generated/models';
import { EstensioniService, FatturazioneImpostazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

const EXTENSION_TYPE_LABELS: Record<ExtensionResponse['type'], string> = {
  PAYMENT: 'Pagamenti',
  SHIPPING: 'Spedizioni',
  VIRTUAL_DELIVERY: 'Consegna prodotti virtuali',
  E_INVOICING: 'Fatturazione elettronica',
  MARKETPLACE: 'Marketplace',
};

/**
 * Estensioni disponibili (pagamenti, spedizioni, SDI, marketplace...) con attivazione e parametri.
 * I parametri segreti non tornano mai dal server: lasciati vuoti restano quelli salvati.
 */
@Component({
  selector: 'app-extensions-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @for (x of extensions(); track x.code) {
        <form class="card stack" (ngSubmit)="save(x, !x.enabled)">
          <div>
            <h2>{{ x.displayName }}</h2>
            <p class="muted">{{ typeLabels[x.type] }} · {{ x.description }}</p>
          </div>
          @for (s of x.settings; track s.key) {
            <label class="field">
              {{ s.label }}{{ s.required ? ' *' : '' }}
              <input
                [name]="x.code + '-' + s.key"
                [type]="s.secret ? 'password' : 'text'"
                [placeholder]="
                  s.secret && s.configured ? 'Salvato: lascia vuoto per non cambiarlo' : ''
                "
                [ngModel]="value(x.code, s.key, s.value ?? '')"
                (ngModelChange)="setValue(x.code, s.key, $event)"
              />
            </label>
          }
          <div class="row">
            <span class="badge" [class.badge--success]="x.enabled">
              {{ x.enabled ? 'Attiva' : 'Non attiva' }}
            </span>
            @if (x.enabled && x.settings.length) {
              <button
                class="btn btn--ghost"
                type="button"
                [disabled]="busy()"
                (click)="save(x, true)"
              >
                Salva parametri
              </button>
            }
            <button class="btn btn--primary" type="submit" [disabled]="busy()">
              {{ x.enabled ? 'Disattiva' : 'Attiva' }}
            </button>
          </div>
        </form>
      } @empty {
        <p class="muted">Nessuna estensione disponibile.</p>
      }
    </div>
  `,
})
export class ExtensionsSection implements OnInit {
  private readonly api = inject(EstensioniService);
  private readonly billing = inject(FatturazioneImpostazioniService);

  /** Solo gli intermediari per lo SDI, che gestisce chi ha la fatturazione. */
  readonly eInvoicing = input(false);

  protected readonly typeLabels = EXTENSION_TYPE_LABELS;
  protected readonly extensions = signal<ExtensionResponse[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly edits = signal<Record<string, Record<string, string>>>({});

  ngOnInit(): void {
    const list = this.eInvoicing()
      ? this.billing.billingSettingsProviders()
      : this.api.extensionList();
    list.subscribe({
      next: (list) => this.extensions.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected value(code: string, key: string, saved: string): string {
    return this.edits()[code]?.[key] ?? saved;
  }

  protected setValue(code: string, key: string, value: string): void {
    this.edits.update((all) => ({ ...all, [code]: { ...all[code], [key]: value } }));
  }

  protected save(extension: ExtensionResponse, enabled: boolean): void {
    this.busy.set(true);
    this.error.set(null);
    const settings: Record<string, string> = {};
    for (const s of extension.settings) {
      settings[s.key] = this.value(extension.code, s.key, s.value ?? '');
    }
    const params = { code: extension.code, body: { enabled, settings } };
    const update = this.eInvoicing()
      ? this.billing.billingSettingsUpdateProvider(params)
      : this.api.extensionUpdate(params);
    update.subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.edits.update((all) => ({ ...all, [extension.code]: {} }));
        this.extensions.update((list) => list.map((x) => (x.code === updated.code ? updated : x)));
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
