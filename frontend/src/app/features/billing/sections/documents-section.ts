import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  BillingIssueResponse,
  BillingSettingsResponse,
  DocumentPageResponse,
  DocumentSummaryResponse,
  RecipientDto,
} from '@core/api/generated/models';
import { FatturazioneImpostazioniService, FatturazioneService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { billsServicesOnly } from '@core/auth/home-path';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { DOCUMENT_TYPE_LABELS, SDI_STATUS_LABELS } from '@shared/util/billing-labels';
import { formatDate, formatMoney } from '@shared/util/format';
import { DocumentDetail } from './document-detail';
import {
  cleanRecipient,
  emptyRecipient,
  RecipientForm,
} from '@shared/components/recipient-form/recipient-form';

type SdiStatus = DocumentSummaryResponse['sdiStatus'];
type DocumentType = DocumentSummaryResponse['type'];

/** Fatture e note di credito, con le vendite da sistemare e la fattura chiesta dopo l'acquisto. */
@Component({
  selector: 'app-documents-section',
  imports: [FormsModule, Alert, DocumentDetail, RecipientForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (settings(); as s) {
      @if (!s.settings) {
        <div class="card stack">
          <h2>La fatturazione non è ancora attiva</h2>
          <p>
            Compila i dati fiscali dell'azienda:
            {{
              servicesOnly
                ? 'da quel momento puoi emettere le fatture dalle proposte della Consulenza.'
                : 'da quel momento ogni ordine incassato avrà la sua fattura o entrerà nei corrispettivi.'
            }}
          </p>
          @if (canManage()) {
            <div>
              <button class="btn btn--primary" type="button" (click)="configure.emit()">
                Compila i dati fiscali
              </button>
            </div>
          }
        </div>
      } @else if (!s.provider) {
        <p class="muted">
          Nessun intermediario attivo per l'invio allo SDI: attivane uno in
          {{ servicesOnly ? 'Dati fiscali' : 'Catalogo, Estensioni' }}, oppure scarica i file XML e
          caricali sul portale Fatture e Corrispettivi.
        </p>
      }
    }

    @if (issues().length) {
      <div class="card stack">
        <h2>Da sistemare</h2>
        <p class="muted">Queste vendite non hanno ancora un documento.</p>
        <table class="table">
          <tbody>
            @for (i of issues(); track i.id) {
              <tr>
                <td>
                  <strong>{{ i.orderNumber }}</strong> {{ i.refund ? '(rimborso)' : '' }}
                </td>
                <td>{{ i.message }}</td>
                <td class="actions">
                  @if (canManage()) {
                    <button class="btn btn--small btn--ghost" type="button" (click)="retry(i)">
                      Riprova
                    </button>
                    @if (!i.refund) {
                      <button
                        class="btn btn--small btn--ghost"
                        type="button"
                        (click)="startIssue(i.orderNumber)"
                      >
                        Correggi i dati
                      </button>
                    }
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }

    <div class="card stack">
      <div class="page-header">
        <h2>Fatture e note di credito</h2>
        @if (canManage() && !servicesOnly && settings()?.settings) {
          <button class="btn btn--primary" type="button" (click)="startIssue('')">
            Fattura per un ordine
          </button>
        }
      </div>
      <form class="filters" (ngSubmit)="load(0)">
        <input name="q" placeholder="Numero, ordine, causale o cliente" [(ngModel)]="q" />
        <select
          name="type"
          aria-label="Tipo di documento"
          [(ngModel)]="type"
          (ngModelChange)="load(0)"
        >
          <option value="">Tutti i documenti</option>
          @for (t of types; track t) {
            <option [value]="t">{{ typeLabels[t] }}</option>
          }
        </select>
        <select
          name="status"
          aria-label="Stato presso lo SDI"
          [(ngModel)]="status"
          (ngModelChange)="load(0)"
        >
          <option value="">Tutti gli stati</option>
          @for (s of statuses; track s) {
            <option [value]="s">{{ statusLabels[s] }}</option>
          }
        </select>
        <button class="btn btn--ghost" type="submit">Cerca</button>
      </form>
      <table class="table">
        <thead>
          <tr>
            <th>Numero</th>
            <th>Data</th>
            <th>{{ servicesOnly ? 'Causale' : 'Ordine' }}</th>
            <th>Cliente</th>
            <th>Totale</th>
            <th>SDI</th>
          </tr>
        </thead>
        <tbody>
          @for (d of page()?.items ?? []; track d.id) {
            <tr>
              <td>
                <button class="link" type="button" (click)="selected.set(d.id)">
                  {{ d.number }}
                </button>
                @if (d.type === 'CREDIT_NOTE') {
                  <span class="badge">Nota di credito</span>
                }
              </td>
              <td>{{ date(d.issueDate) }}</td>
              <td>{{ d.orderNumber ?? d.subject }}</td>
              <td>{{ d.recipientName }}</td>
              <td>{{ d.type === 'CREDIT_NOTE' ? '−' : '' }}{{ money(d.total, 'EUR') }}</td>
              <td>
                {{ statusLabels[d.sdiStatus] }}
                @if (d.sdiMessage) {
                  <br /><span class="muted">{{ d.sdiMessage }}</span>
                }
              </td>
            </tr>
          } @empty {
            <tr>
              <td colspan="6">Nessun documento.</td>
            </tr>
          }
        </tbody>
      </table>
      @if (page(); as p) {
        @if (p.total > p.size) {
          <div class="pager">
            <button
              class="btn btn--small"
              type="button"
              [disabled]="p.page === 0"
              (click)="load(p.page - 1)"
            >
              Precedenti
            </button>
            <span>Pagina {{ p.page + 1 }}</span>
            <button
              class="btn btn--small"
              type="button"
              [disabled]="(p.page + 1) * p.size >= p.total"
              (click)="load(p.page + 1)"
            >
              Successivi
            </button>
          </div>
        }
      }
    </div>

    @if (draft(); as d) {
      <form class="card stack" (ngSubmit)="issue(d)">
        <h2>Fattura per un ordine</h2>
        <p class="muted">
          Vale per gli ordini già incassati. Se l'ordine era nei corrispettivi viene stornato da
          solo, e i rimborsi già fatti diventano note di credito.
        </p>
        <label class="field"
          >Numero dell'ordine
          <input
            name="orderNumber"
            required
            maxlength="20"
            placeholder="W-00001"
            [(ngModel)]="d.orderNumber"
        /></label>
        <label class="check">
          <input type="checkbox" name="fromCheckout" [(ngModel)]="d.fromCheckout" />
          Usa i dati di fatturazione lasciati nell'ordine
        </label>
        @if (!d.fromCheckout) {
          <app-recipient-form [value]="d.recipient" />
        }
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">Emetti fattura</button>
          <button class="btn btn--ghost" type="button" (click)="draft.set(null)">Annulla</button>
        </div>
      </form>
    }
    @if (selected(); as id) {
      <app-document-detail
        [documentId]="id"
        [canManage]="canManage()"
        [canSend]="!!settings()?.provider"
        (changed)="load(page()?.page ?? 0)"
        (closed)="selected.set(null)"
      />
    }
  `,
  styles: `
    :host > * {
      display: block;
      margin-bottom: 1rem;
    }
    :host > .stack {
      display: grid;
    }
    .filters {
      display: flex;
      gap: 0.6rem;
      flex-wrap: wrap;
    }
    .filters > input {
      flex: 1 1 16rem;
      width: auto;
    }
    .filters > select {
      width: auto;
    }
    .link {
      padding: 0;
      border: 0;
      background: none;
      color: var(--color-primary);
      font: inherit;
      font-weight: 600;
      cursor: pointer;
      text-decoration: underline;
    }
    .pager {
      display: flex;
      gap: 1rem;
      align-items: center;
      justify-content: center;
    }
  `,
})
export class DocumentsSection implements OnInit {
  private readonly api = inject(FatturazioneService);
  private readonly settingsApi = inject(FatturazioneImpostazioniService);
  private readonly session = inject(AuthSession);

  /** L'utente vuole compilare i dati fiscali. */
  readonly configure = output<void>();

  protected readonly page = signal<DocumentPageResponse | null>(null);
  protected readonly settings = signal<BillingSettingsResponse | null>(null);
  protected readonly issues = signal<BillingIssueResponse[]>([]);
  protected readonly selected = signal<string | null>(null);
  protected readonly draft = signal<{
    orderNumber: string;
    fromCheckout: boolean;
    recipient: RecipientDto;
  } | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly canManage = computed(() => this.session.can('INVOICES_MANAGE'));
  protected readonly servicesOnly = billsServicesOnly(this.session);
  protected readonly typeLabels = DOCUMENT_TYPE_LABELS;
  protected readonly statusLabels = SDI_STATUS_LABELS;
  protected readonly types = Object.keys(DOCUMENT_TYPE_LABELS) as DocumentType[];
  protected readonly statuses = Object.keys(SDI_STATUS_LABELS) as SdiStatus[];
  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected q = '';
  protected type: DocumentType | '' = '';
  protected status: SdiStatus | '' = '';

  ngOnInit(): void {
    this.settingsApi.billingSettingsSettings().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (e: unknown) => this.fail(e),
    });
    this.api.billingIssues().subscribe({
      next: (issues) => this.issues.set(issues),
      error: (e: unknown) => this.fail(e),
    });
    this.load(0);
  }

  protected load(page: number): void {
    this.api
      .billingDocuments({
        q: this.q || undefined,
        type: this.type || undefined,
        status: this.status || undefined,
        page,
        size: 20,
      })
      .subscribe({
        next: (result) => this.page.set(result),
        error: (e: unknown) => this.fail(e),
      });
  }

  protected retry(issue: BillingIssueResponse): void {
    this.error.set(null);
    this.api.billingRetry({ id: issue.id }).subscribe({
      next: (issues) => {
        this.issues.set(issues);
        this.load(0);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected startIssue(orderNumber: string): void {
    this.selected.set(null);
    this.draft.set({ orderNumber, fromCheckout: false, recipient: emptyRecipient() });
  }

  protected issue(draft: {
    orderNumber: string;
    fromCheckout: boolean;
    recipient: RecipientDto;
  }): void {
    this.busy.set(true);
    this.error.set(null);
    this.api
      .billingIssue({
        body: {
          orderNumber: draft.orderNumber.trim(),
          recipient: draft.fromCheckout ? undefined : cleanRecipient(draft.recipient),
        },
      })
      .subscribe({
        next: (document) => {
          this.busy.set(false);
          this.draft.set(null);
          this.selected.set(document.id);
          this.issues.update((list) => list.filter((i) => i.orderNumber !== document.orderNumber));
          this.load(0);
        },
        error: (e: unknown) => this.fail(e),
      });
  }

  private fail(e: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(e));
  }
}
