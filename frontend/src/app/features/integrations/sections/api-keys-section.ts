import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiKeyResponse } from '@core/api/generated/models';
import { IntegrazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate, formatDateTime } from '@shared/util/format';
import { ApiScope, SCOPE_LABELS } from './integration-labels';
import { IntegrationSwitch } from './integration-switch';
import { SecretBox } from './secret-box';

/** Chiavi con cui altri programmi leggono e scrivono i dati dell'azienda. */
@Component({
  selector: 'app-api-keys-section',
  imports: [FormsModule, Alert, IntegrationSwitch, SecretBox],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <app-integration-switch
        field="apiEnabled"
        label="API pubblica"
        help="Permette al tuo gestionale o ad altri programmi di leggere e aggiornare prodotti, giacenze e ordini."
      />
      <div class="card stack">
        <div class="page-header">
          <h2>Chiavi</h2>
          @if (!writing()) {
            <button class="btn btn--primary" type="button" (click)="start()">Nuova chiave</button>
          }
        </div>
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (secret(); as value) {
          <app-secret-box label="La tua nuova chiave" [value]="value" (closed)="secret.set(null)" />
        }
        @if (writing()) {
          <form class="stack" (ngSubmit)="create()" #f="ngForm">
            <div class="row">
              <label class="field"
                >Nome
                <input
                  name="name"
                  required
                  maxlength="100"
                  placeholder="Es. Gestionale"
                  [(ngModel)]="name"
                />
              </label>
              <label class="field"
                >Scadenza (facoltativa)
                <input name="expiresOn" type="date" [(ngModel)]="expiresOn" />
              </label>
            </div>
            <fieldset class="options">
              <legend>Cosa può fare</legend>
              @for (s of scopes; track s[0]) {
                <label class="check"
                  ><input
                    type="checkbox"
                    [name]="s[0]"
                    [ngModel]="chosen().includes(s[0])"
                    (ngModelChange)="choose(s[0], $event)"
                  />
                  {{ s[1] }}</label
                >
              }
            </fieldset>
            <div class="actions">
              <button
                class="btn btn--primary"
                type="submit"
                [disabled]="busy() || !f.valid || !chosen().length"
              >
                Crea la chiave
              </button>
              <button class="btn btn--ghost" type="button" (click)="writing.set(false)">
                Annulla
              </button>
            </div>
          </form>
        }
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Nome</th>
              <th scope="col">Inizia con</th>
              <th scope="col">Permessi</th>
              <th scope="col">Ultimo uso</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (k of keys(); track k.id) {
              <tr>
                <td>
                  {{ k.name }}
                  @if (!k.active) {
                    <span class="badge badge--danger">Revocata</span>
                  } @else if (k.expiresAt) {
                    <div class="muted">Scade il {{ date(k.expiresAt) }}</div>
                  }
                </td>
                <td>
                  <code>{{ k.prefix }}…</code>
                </td>
                <td>{{ names(k) }}</td>
                <td>{{ k.lastUsedAt ? dateTime(k.lastUsedAt) : 'Mai' }}</td>
                <td>
                  @if (k.active) {
                    <button
                      class="btn btn--danger btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="revoke(k)"
                    >
                      Revoca
                    </button>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">Nessuna chiave.</td>
              </tr>
            }
          </tbody>
        </table>
        <p class="muted">
          Le chiamate vanno a <code>{{ address }}</code> con la chiave nell'header
          <code>Authorization: Bearer</code>.
        </p>
      </div>
    </div>
  `,
  styles: `
    .options {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(17rem, 1fr));
      gap: 0.5rem 1rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
      padding: 1rem;
    }
  `,
})
export class ApiKeysSection implements OnInit {
  private readonly api = inject(IntegrazioniService);

  protected readonly scopes = Object.entries(SCOPE_LABELS) as [ApiScope, string][];
  protected readonly address = `${location.origin}/api/public/v1`;
  protected readonly date = formatDate;
  protected readonly dateTime = formatDateTime;
  protected readonly keys = signal<ApiKeyResponse[]>([]);
  protected readonly writing = signal(false);
  protected readonly chosen = signal<ApiScope[]>([]);
  protected readonly secret = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected name = '';
  protected expiresOn = '';

  ngOnInit(): void {
    this.load();
  }

  protected names(key: ApiKeyResponse): string {
    return key.scopes.map((s) => SCOPE_LABELS[s]).join(', ');
  }

  protected start(): void {
    this.name = '';
    this.expiresOn = '';
    this.chosen.set([]);
    this.secret.set(null);
    this.writing.set(true);
  }

  protected choose(scope: ApiScope, on: boolean): void {
    this.chosen.update((list) => (on ? [...list, scope] : list.filter((s) => s !== scope)));
  }

  protected create(): void {
    this.begin();
    // Vale fino alla fine del giorno scelto.
    const expiresAt = this.expiresOn
      ? new Date(`${this.expiresOn}T23:59:59`).toISOString()
      : undefined;
    this.api
      .integrationCreateApiKey({ body: { name: this.name, scopes: this.chosen(), expiresAt } })
      .subscribe({
        next: (created) => {
          this.busy.set(false);
          this.writing.set(false);
          this.secret.set(created.secret);
          this.load();
        },
        error: (e: unknown) => this.fail(e),
      });
  }

  protected revoke(key: ApiKeyResponse): void {
    this.begin();
    this.api.integrationRevokeApiKey({ id: key.id }).subscribe({
      next: () => {
        this.busy.set(false);
        this.load();
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private load(): void {
    this.api.integrationApiKeys().subscribe({
      next: (keys) => this.keys.set(keys),
      error: (e: unknown) => this.fail(e),
    });
  }

  private begin(): void {
    this.busy.set(true);
    this.error.set(null);
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}
