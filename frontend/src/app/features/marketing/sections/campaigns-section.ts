import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  OnInit,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import {
  CampaignRequest,
  CampaignResponse,
  ShopProduct,
  StorefrontResponse,
} from '@core/api/generated/models';
import { MarketingService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { formatDateTime } from '@shared/util/format';
import { Observable } from 'rxjs';
import { CAMPAIGN_STATUS_LABELS } from './marketing-labels';

interface Draft {
  id: string | null;
  storefrontId: string;
  subject: string;
  body: string;
  language: string;
  products: { id: string; title: string }[];
}

/** Newsletter: elenco con gli esiti, scrittura con anteprima, prova e invio subito o programmato. */
@Component({
  selector: 'app-campaigns-section',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="page-header">
        <h2>Newsletter</h2>
        @if (!draft()) {
          <button
            class="btn btn--primary"
            type="button"
            [disabled]="!storefronts().length"
            (click)="write(null)"
          >
            Nuova newsletter
          </button>
        }
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (draft(); as d) {
        <form class="stack" (ngSubmit)="save()" #f="ngForm">
          <div class="row">
            @if (storefronts().length > 1) {
              <label class="field"
                >Insegna
                <select name="storefront" [(ngModel)]="d.storefrontId">
                  @for (s of storefronts(); track s.id) {
                    <option [value]="s.id">{{ s.name }}</option>
                  }
                </select>
              </label>
            }
            <label class="field"
              >A chi
              <select name="language" [(ngModel)]="d.language">
                <option value="">Tutti gli iscritti</option>
                @for (l of languages(); track l) {
                  <option [value]="l">Solo chi legge in {{ l.toUpperCase() }}</option>
                }
              </select>
            </label>
          </div>
          <label class="field"
            >Oggetto <input name="subject" required maxlength="150" [(ngModel)]="d.subject"
          /></label>
          <label class="field"
            >Testo
            <textarea
              name="body"
              rows="10"
              required
              maxlength="10000"
              [(ngModel)]="d.body"
            ></textarea>
          </label>
          <p class="muted">
            Una riga vuota separa i paragrafi e gli indirizzi diventano link. Scrivi
            <code>{{ '{nome}' }}</code> dove vuoi il nome dell'iscritto.
          </p>
          <fieldset class="stack products">
            <legend>Prodotti da mostrare</legend>
            <label class="field"
              >Cerca un prodotto in vendita
              <input
                name="search"
                type="search"
                autocomplete="off"
                [ngModel]="search()"
                (ngModelChange)="find($event)"
              />
            </label>
            @if (found().length) {
              <div class="actions">
                @for (p of found(); track p.id) {
                  <button class="btn btn--ghost btn--small" type="button" (click)="add(d, p)">
                    Aggiungi {{ p.title }}
                  </button>
                }
              </div>
            }
            @for (p of d.products; track p.id) {
              <div class="picked">
                <span>{{ p.title }}</span>
                <button
                  class="btn btn--ghost btn--small"
                  type="button"
                  [attr.aria-label]="'Togli ' + p.title"
                  (click)="drop(d, p.id)"
                >
                  Togli
                </button>
              </div>
            } @empty {
              <p class="muted">Nessun prodotto: la newsletter contiene solo il testo.</p>
            }
          </fieldset>
          <div class="actions">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
              Salva la bozza
            </button>
            <button
              class="btn btn--ghost"
              type="button"
              [disabled]="busy() || !f.valid"
              (click)="preview(body(d))"
            >
              Anteprima
            </button>
            <button class="btn btn--ghost" type="button" (click)="draft.set(null)">Annulla</button>
          </div>
        </form>
      }
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Oggetto</th>
            <th scope="col">Stato</th>
            <th scope="col">Iscritti</th>
            <th scope="col">Email spedite</th>
            <th scope="col"><span class="visually-hidden">Azioni</span></th>
          </tr>
        </thead>
        <tbody>
          @for (c of campaigns(); track c.id) {
            <tr>
              <td>{{ c.subject }}</td>
              <td>
                <span class="badge">{{ labels[c.status] }}</span>
                @if (when(c); as text) {
                  <div class="muted">{{ text }}</div>
                }
              </td>
              <td>
                {{ c.startedAt ? c.recipients : c.audience }}
              </td>
              <td>
                @if (c.startedAt) {
                  {{ c.delivered }}
                  @if (c.failed) {
                    <span class="badge badge--danger">{{ c.failed }} non riuscite</span>
                  }
                } @else {
                  <span class="muted">Non ancora partita</span>
                }
              </td>
              <td>
                <div class="actions">
                  <button
                    class="btn btn--ghost btn--small"
                    type="button"
                    (click)="preview(requestOf(c))"
                  >
                    Anteprima
                  </button>
                  @if (c.status === 'DRAFT') {
                    <button class="btn btn--ghost btn--small" type="button" (click)="write(c)">
                      Modifica
                    </button>
                    <button class="btn btn--primary btn--small" type="button" (click)="ask(c)">
                      Invia…
                    </button>
                  }
                  @if (c.status === 'SCHEDULED' || c.status === 'SENDING') {
                    <button
                      class="btn btn--danger btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="cancel(c)"
                    >
                      Ferma
                    </button>
                  } @else {
                    <button
                      class="btn btn--danger btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="remove(c)"
                    >
                      Elimina
                    </button>
                  }
                </div>
              </td>
            </tr>
          } @empty {
            <tr>
              <td colspan="5" class="muted">Nessuna newsletter: scrivi la prima.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    @if (html(); as content) {
      <app-modal label="Anteprima dell'email" (closed)="html.set(null)">
        <iframe title="Anteprima dell'email" sandbox="" [srcdoc]="content"></iframe>
      </app-modal>
    }
    @if (sending(); as c) {
      <app-modal label="Invia la newsletter" (closed)="sending.set(null)">
        <div class="stack">
          <p>
            <strong>{{ c.subject }}</strong> andrà a {{ c.audience }}
            {{ c.audience === 1 ? 'iscritto' : 'iscritti' }}.
          </p>
          <div class="test">
            <label class="field"
              >Prima mandala a te per prova
              <input
                name="testEmail"
                type="email"
                [(ngModel)]="testEmail"
                placeholder="La tua email"
            /></label>
            <button
              class="btn btn--ghost"
              type="button"
              [disabled]="busy() || !testEmail"
              (click)="test(c)"
            >
              Invia la prova
            </button>
          </div>
          <label class="field"
            >Quando (vuoto: parte subito)
            <input name="at" type="datetime-local" [(ngModel)]="at" />
          </label>
          @if (sendError(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          @if (tested()) {
            <app-alert tone="success">Prova in arrivo a {{ tested() }}.</app-alert>
          }
          <div class="actions">
            <button
              class="btn btn--primary"
              type="button"
              [disabled]="busy() || !c.audience"
              (click)="schedule(c)"
            >
              {{ at ? 'Programma invio' : 'Invia adesso' }}
            </button>
            <button class="btn btn--ghost" type="button" (click)="sending.set(null)">Chiudi</button>
          </div>
        </div>
      </app-modal>
    }
  `,
  styles: `
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
    }
    .products {
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
      padding: 1rem;
    }
    .picked {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1rem;
    }
    .test {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      align-items: flex-end;
    }
    .test .field {
      flex: 1 1 14rem;
    }
    iframe {
      width: 100%;
      height: 65vh;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
      background: #f4f5f7;
    }
  `,
})
export class CampaignsSection implements OnInit {
  private readonly api = inject(MarketingService);
  private readonly sanitizer = inject(DomSanitizer);

  readonly storefronts = input.required<StorefrontResponse[]>();

  protected readonly labels = CAMPAIGN_STATUS_LABELS;
  protected readonly campaigns = signal<CampaignResponse[]>([]);
  protected readonly draft = signal<Draft | null>(null);
  protected readonly search = signal('');
  protected readonly found = signal<ShopProduct[]>([]);
  protected readonly html = signal<SafeHtml | null>(null);
  protected readonly sending = signal<CampaignResponse | null>(null);
  protected readonly sendError = signal<string | null>(null);
  protected readonly tested = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected testEmail = '';
  protected at = '';

  /** Lingue in cui un'insegna puo' avere iscritti. */
  protected readonly languages = computed(() => [
    ...new Set(this.storefronts().flatMap((s) => s.languages)),
  ]);

  ngOnInit(): void {
    this.load();
  }

  protected write(campaign: CampaignResponse | null): void {
    this.notice.set(null);
    this.error.set(null);
    this.search.set('');
    this.found.set([]);
    this.draft.set({
      id: campaign?.id ?? null,
      storefrontId: campaign?.storefrontId ?? this.storefronts()[0].id,
      subject: campaign?.subject ?? '',
      body: campaign?.body ?? 'Ciao {nome},\n\n',
      language: campaign?.language ?? '',
      products: (campaign?.productIds ?? []).map((id) => ({ id, title: 'Prodotto scelto' })),
    });
    if (campaign?.productIds.length) {
      this.api
        .marketingProducts({ storefrontId: campaign.storefrontId, ids: campaign.productIds })
        .subscribe((products) =>
          this.draft.update(
            (d) => d && { ...d, products: products.map(({ id, title }) => ({ id, title })) },
          ),
        );
    }
  }

  protected find(text: string): void {
    this.search.set(text);
    const storefrontId = this.draft()?.storefrontId;
    if (text.trim().length < 2 || !storefrontId) {
      this.found.set([]);
      return;
    }
    this.api.marketingProducts({ storefrontId, q: text.trim() }).subscribe({
      next: (products) => {
        // Una risposta lenta non copre una ricerca piu' recente.
        if (this.search() === text) {
          const chosen = this.draft()?.products.map((p) => p.id) ?? [];
          this.found.set(products.filter((p) => !chosen.includes(p.id)));
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected add(draft: Draft, product: ShopProduct): void {
    draft.products.push({ id: product.id, title: product.title });
    this.found.update((list) => list.filter((p) => p.id !== product.id));
  }

  protected drop(draft: Draft, id: string): void {
    draft.products = draft.products.filter((p) => p.id !== id);
  }

  protected body(draft: Draft): CampaignRequest {
    return {
      storefrontId: draft.storefrontId,
      subject: draft.subject,
      body: draft.body,
      language: draft.language || undefined,
      productIds: draft.products.map((p) => p.id),
    };
  }

  protected requestOf(campaign: CampaignResponse): CampaignRequest {
    const { storefrontId, subject, body, language, productIds } = campaign;
    return { storefrontId, subject, body, language: language ?? undefined, productIds };
  }

  protected save(): void {
    const draft = this.draft()!;
    const body = this.body(draft);
    const request = draft.id
      ? this.api.marketingUpdateCampaign({ id: draft.id, body })
      : this.api.marketingCreateCampaign({ body });
    this.run(request, 'Bozza salvata.', () => this.draft.set(null));
  }

  /** L'HTML arriva dal nostro server e l'iframe isolato non esegue script. */
  protected preview(body: CampaignRequest): void {
    this.error.set(null);
    this.api.marketingPreviewCampaign({ body }).subscribe({
      next: (mail) => this.html.set(this.sanitizer.bypassSecurityTrustHtml(mail.html)),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected ask(campaign: CampaignResponse): void {
    this.at = '';
    this.sendError.set(null);
    this.tested.set(null);
    this.sending.set(campaign);
  }

  protected test(campaign: CampaignResponse): void {
    const email = this.testEmail;
    this.busy.set(true);
    this.sendError.set(null);
    this.api.marketingTestCampaign({ id: campaign.id, body: { email } }).subscribe({
      next: () => {
        this.busy.set(false);
        this.tested.set(email);
      },
      error: (e: unknown) => this.failSend(e),
    });
  }

  protected schedule(campaign: CampaignResponse): void {
    const at = this.at ? new Date(this.at).toISOString() : undefined;
    this.busy.set(true);
    this.sendError.set(null);
    this.api.marketingScheduleCampaign({ id: campaign.id, body: { at } }).subscribe({
      next: () => {
        this.busy.set(false);
        this.sending.set(null);
        this.notice.set(at ? `Newsletter programmata.` : 'La newsletter è in partenza.');
        this.load();
      },
      error: (e: unknown) => this.failSend(e),
    });
  }

  protected cancel(campaign: CampaignResponse): void {
    this.run(this.api.marketingCancelCampaign({ id: campaign.id }), 'Invio fermato.');
  }

  protected remove(campaign: CampaignResponse): void {
    this.run(this.api.marketingDeleteCampaign({ id: campaign.id }), 'Newsletter eliminata.');
  }

  protected when(campaign: CampaignResponse): string | null {
    const at = campaign.sentAt ?? campaign.startedAt ?? campaign.scheduledAt;
    return at ? formatDateTime(at) : null;
  }

  private failSend(error: unknown): void {
    this.busy.set(false);
    this.sendError.set(problemMessage(error));
  }

  private run(request: Observable<unknown>, done: string, after?: () => void): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.notice.set(done);
        after?.();
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.marketingCampaigns().subscribe({
      next: (campaigns) => this.campaigns.set(campaigns),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
