import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { WebhookDeliveryPageResponse, WebhookResponse } from '@core/api/generated/models';
import { IntegrazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime } from '@shared/util/format';
import { Observable } from 'rxjs';
import { DELIVERY_STATUS_LABELS, EVENT_LABELS, WebhookEvent } from './integration-labels';
import { IntegrationSwitch } from './integration-switch';
import { SecretBox } from './secret-box';

interface Draft {
  id: string | null;
  url: string;
  description: string;
  events: WebhookEvent[];
  active: boolean;
}

/** Indirizzi da avvisare quando succede qualcosa, con le consegne e i loro errori. */
@Component({
  selector: 'app-webhooks-section',
  imports: [FormsModule, Alert, IntegrationSwitch, SecretBox],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <app-integration-switch
        field="webhooksEnabled"
        label="Webhook"
        help="Orbita avvisa da sola i tuoi programmi quando cambia un ordine, un prodotto o una giacenza."
      />
      <div class="card stack">
        <div class="page-header">
          <h2>Indirizzi da avvisare</h2>
          @if (!draft()) {
            <button class="btn btn--primary" type="button" (click)="write(null)">
              Nuovo webhook
            </button>
          }
        </div>
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (secret(); as value) {
          <app-secret-box
            label="Segreto per verificare le firme"
            [value]="value"
            (closed)="secret.set(null)"
          />
        }
        @if (draft(); as d) {
          <form class="stack" (ngSubmit)="save(d)" #f="ngForm">
            <label class="field"
              >Indirizzo
              <input
                name="url"
                type="url"
                required
                maxlength="500"
                placeholder="https://"
                [(ngModel)]="d.url"
              />
            </label>
            <label class="field"
              >Descrizione (facoltativa)
              <input name="description" maxlength="200" [(ngModel)]="d.description" />
            </label>
            <fieldset class="options">
              <legend>Quando avvisare</legend>
              @for (e of events; track e[0]) {
                <label class="check"
                  ><input
                    type="checkbox"
                    [name]="e[0]"
                    [ngModel]="d.events.includes(e[0])"
                    (ngModelChange)="choose(d, e[0], $event)"
                  />
                  {{ e[1] }}</label
                >
              }
            </fieldset>
            <label class="check"
              ><input name="active" type="checkbox" [(ngModel)]="d.active" /> Attivo</label
            >
            <div class="actions">
              <button
                class="btn btn--primary"
                type="submit"
                [disabled]="busy() || !f.valid || !d.events.length"
              >
                Salva
              </button>
              <button class="btn btn--ghost" type="button" (click)="draft.set(null)">
                Annulla
              </button>
            </div>
          </form>
        }
        @for (w of webhooks(); track w.id) {
          <article>
            <div class="head">
              <strong>{{ w.url }}</strong>
              @if (!w.active) {
                <span class="badge">Non attivo</span>
              }
            </div>
            @if (w.description) {
              <div>{{ w.description }}</div>
            }
            <div class="muted">{{ names(w) }}</div>
            <div class="actions">
              <button
                class="btn btn--ghost btn--small"
                type="button"
                [attr.aria-expanded]="open() === w.id"
                (click)="toggle(w.id)"
              >
                {{ open() === w.id ? 'Nascondi le consegne' : 'Consegne' }}
              </button>
              <button
                class="btn btn--ghost btn--small"
                type="button"
                [disabled]="busy()"
                (click)="test(w)"
              >
                Manda una prova
              </button>
              <button class="btn btn--ghost btn--small" type="button" (click)="write(w)">
                Modifica
              </button>
              <button
                class="btn btn--ghost btn--small"
                type="button"
                [disabled]="busy()"
                (click)="rotate(w)"
              >
                Cambia il segreto
              </button>
              <button
                class="btn btn--danger btn--small"
                type="button"
                [disabled]="busy()"
                (click)="remove(w)"
              >
                Elimina
              </button>
            </div>
            @if (open() === w.id && deliveries(); as page) {
              <table class="table">
                <thead>
                  <tr>
                    <th scope="col">Quando</th>
                    <th scope="col">Evento</th>
                    <th scope="col">Esito</th>
                    <th scope="col">Tentativi</th>
                    <th scope="col"><span class="visually-hidden">Azioni</span></th>
                  </tr>
                </thead>
                <tbody>
                  @for (d of page.items; track d.id) {
                    <tr>
                      <td>{{ dateTime(d.createdAt) }}</td>
                      <td>
                        <details>
                          <summary>{{ eventLabels[d.event] }}</summary>
                          <pre>{{ pretty(d.body) }}</pre>
                        </details>
                      </td>
                      <td>
                        <span class="badge" [class.badge--danger]="d.status === 'FAILED'">{{
                          statusLabels[d.status]
                        }}</span>
                        @if (d.error) {
                          <div class="muted">{{ d.error }}</div>
                        }
                        @if (d.status === 'PENDING' && d.attempts && d.nextAttemptAt) {
                          <div class="muted">Riprovo {{ dateTime(d.nextAttemptAt) }}</div>
                        }
                      </td>
                      <td>{{ d.attempts }}</td>
                      <td>
                        <button
                          class="btn btn--ghost btn--small"
                          type="button"
                          [disabled]="busy()"
                          (click)="retry(d.id)"
                        >
                          Rimanda
                        </button>
                      </td>
                    </tr>
                  } @empty {
                    <tr>
                      <td colspan="5" class="muted">Ancora nessuna consegna.</td>
                    </tr>
                  }
                </tbody>
              </table>
              <div class="actions">
                <button class="btn btn--ghost btn--small" type="button" (click)="show(w.id)">
                  Aggiorna
                </button>
                @if (page.total > page.items.length) {
                  <span class="muted">Le ultime {{ page.items.length }} di {{ page.total }}</span>
                }
              </div>
            }
          </article>
        } @empty {
          <p class="muted">Nessun indirizzo.</p>
        }
      </div>
    </div>
  `,
  styles: `
    .options {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(12rem, 1fr));
      gap: 0.5rem 1rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
      padding: 1rem;
    }
    article {
      display: grid;
      gap: 0.5rem;
      padding-block: 1rem;
      border-top: 1px solid var(--color-border);
    }
    .head {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      overflow-wrap: anywhere;
    }
    pre {
      max-width: 34rem;
      max-height: 18rem;
      overflow: auto;
      font-size: 0.8rem;
    }
  `,
})
export class WebhooksSection implements OnInit {
  private readonly api = inject(IntegrazioniService);

  protected readonly eventLabels = EVENT_LABELS;
  protected readonly statusLabels = DELIVERY_STATUS_LABELS;
  protected readonly events = (Object.entries(EVENT_LABELS) as [WebhookEvent, string][]).filter(
    ([event]) => event !== 'PING',
  );
  protected readonly dateTime = formatDateTime;
  protected readonly webhooks = signal<WebhookResponse[]>([]);
  protected readonly draft = signal<Draft | null>(null);
  protected readonly secret = signal<string | null>(null);
  protected readonly open = signal<string | null>(null);
  protected readonly deliveries = signal<WebhookDeliveryPageResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.load();
  }

  protected names(webhook: WebhookResponse): string {
    return webhook.events.map((e) => EVENT_LABELS[e]).join(', ');
  }

  protected pretty(body: string): string {
    return JSON.stringify(JSON.parse(body), null, 2);
  }

  protected write(webhook: WebhookResponse | null): void {
    this.error.set(null);
    this.secret.set(null);
    this.draft.set({
      id: webhook?.id ?? null,
      url: webhook?.url ?? '',
      description: webhook?.description ?? '',
      events: [...(webhook?.events ?? [])],
      active: webhook?.active ?? true,
    });
  }

  protected choose(draft: Draft, event: WebhookEvent, on: boolean): void {
    draft.events = on ? [...draft.events, event] : draft.events.filter((e) => e !== event);
  }

  protected save(draft: Draft): void {
    const { id, url, events, active } = draft;
    const body = { url, events, active, description: draft.description || undefined };
    const request = id
      ? this.api.integrationUpdateWebhook({ id, body })
      : this.api.integrationCreateWebhook({ body });
    this.run(request, (saved) => {
      this.draft.set(null);
      this.secret.set(saved.secret);
      this.load();
    });
  }

  protected rotate(webhook: WebhookResponse): void {
    this.run(this.api.integrationRotateWebhookSecret({ id: webhook.id }), (changed) =>
      this.secret.set(changed.secret),
    );
  }

  protected remove(webhook: WebhookResponse): void {
    this.run(this.api.integrationDeleteWebhook({ id: webhook.id }), () => this.load());
  }

  protected test(webhook: WebhookResponse): void {
    this.run(this.api.integrationTestWebhook({ id: webhook.id }), () => this.show(webhook.id));
  }

  protected retry(id: string): void {
    this.run(this.api.integrationRetryDelivery({ id }), () => this.show(this.open()!));
  }

  protected toggle(id: string): void {
    if (this.open() === id) {
      this.open.set(null);
    } else {
      this.show(id);
    }
  }

  protected show(id: string): void {
    if (this.open() !== id) {
      this.deliveries.set(null);
    }
    this.open.set(id);
    this.api.integrationWebhookDeliveries({ id }).subscribe({
      next: (page) => {
        if (this.open() === id) {
          this.deliveries.set(page);
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private load(): void {
    this.api.integrationWebhooks().subscribe({
      next: (webhooks) => this.webhooks.set(webhooks),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private run<T>(request: Observable<T>, done: (result: T) => void): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (result) => {
        this.busy.set(false);
        done(result);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
