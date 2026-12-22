import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, Subscription } from 'rxjs';
import { SupportPageResponse, SupportRequestResponse } from '@core/api/generated/models';
import { AssistenzaService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { Alert } from '@shared/ui/alert/alert';
import { SupportRecipients } from './support-recipients';

type Status = SupportRequestResponse['status'];

const PAGE_SIZE = 25;

const STATUS_LABELS: Record<Status, string> = {
  OPEN: 'Da gestire',
  ANSWERED: 'Risposto',
  CLOSED: 'Chiusa',
};

const TABS: readonly { status: Status | null; label: string }[] = [
  { status: 'OPEN', label: 'Da gestire' },
  { status: 'ANSWERED', label: 'In attesa del cliente' },
  { status: 'CLOSED', label: 'Chiuse' },
  { status: null, label: 'Tutte' },
];

/** Richieste di assistenza dei clienti, da negozio e salone: elenco e conversazione. */
@Component({
  selector: 'app-support-page',
  imports: [FormsModule, DatePipe, Alert, SupportRecipients],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <div class="page-header">
        <h1>Assistenza</h1>
      </div>
      @if (needsTenant()) {
        <app-alert tone="info">Scegli un’azienda dal menu per vederne le richieste.</app-alert>
      } @else {
        @if (canConfigure) {
          <app-support-recipients />
        }
        <div class="tabs" role="tablist">
          @for (t of tabs; track t.label) {
            <button
              type="button"
              role="tab"
              [attr.aria-selected]="status() === t.status"
              (click)="filter(t.status)"
            >
              {{ t.label }}
              @if (t.status === 'OPEN' && list()?.open) {
                <span class="badge badge--warning">{{ list()?.open }}</span>
              }
            </button>
          }
        </div>
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        <div class="split">
          <div class="card list">
            @for (r of list()?.items; track r.id) {
              <button
                type="button"
                class="item"
                [class.selected]="current()?.id === r.id"
                (click)="open(r.id)"
              >
                <span class="line">
                  <strong>{{ r.subject }}</strong>
                  @if (status() === null) {
                    <span class="badge" [class.badge--warning]="r.status === 'OPEN'">{{
                      labels[r.status]
                    }}</span>
                  }
                </span>
                <span class="line muted">
                  <span>{{ r.customerName }}</span>
                  <span>{{ r.lastMessageAt | date: 'd MMM, HH:mm' }}</span>
                </span>
                @if (r.referenceLabel) {
                  <span class="muted">{{ r.referenceLabel }}</span>
                }
              </button>
            }
            @if (list()?.items?.length === 0) {
              <p class="muted empty">Nessuna richiesta.</p>
            }
            @if (pages() > 1) {
              <div class="row pager">
                <button
                  class="btn btn--small btn--ghost"
                  type="button"
                  [disabled]="page() === 0"
                  (click)="go(page() - 1)"
                >
                  Precedente
                </button>
                <span class="muted">{{ page() + 1 }} di {{ pages() }}</span>
                <button
                  class="btn btn--small btn--ghost"
                  type="button"
                  [disabled]="page() + 1 >= pages()"
                  (click)="go(page() + 1)"
                >
                  Successiva
                </button>
              </div>
            }
          </div>
          @if (current(); as r) {
            <article class="card stack">
              <div class="line">
                <div>
                  <h2>{{ r.subject }}</h2>
                  <span class="muted"
                    >{{ r.number }}
                    @if (r.referenceLabel) {
                      · {{ r.referenceLabel }}
                    }
                  </span>
                </div>
                <span
                  class="badge"
                  [class.badge--warning]="r.status === 'OPEN'"
                  [class.badge--success]="r.status === 'ANSWERED'"
                  >{{ labels[r.status] }}</span
                >
              </div>
              <p>
                {{ r.customerName }}
                @if (r.guest) {
                  (senza account)
                }
                ·
                <a [href]="'mailto:' + r.customerEmail">{{ r.customerEmail }}</a>
                @if (r.customerPhone) {
                  · <a [href]="'tel:' + r.customerPhone">{{ r.customerPhone }}</a>
                }
              </p>
              @for (m of r.messages; track $index) {
                <div class="message" [class.staff]="m.fromStaff">
                  <div class="muted">
                    {{ m.authorName }} · {{ m.sentAt | date: 'd MMM y, HH:mm' }}
                  </div>
                  <p>{{ m.body }}</p>
                </div>
              }
              @if (r.status === 'CLOSED') {
                <div>
                  <button class="btn" type="button" [disabled]="busy()" (click)="reopen(r)">
                    Riapri
                  </button>
                </div>
              } @else {
                <form class="stack" (ngSubmit)="answer(r)">
                  <label class="field"
                    >Risposta
                    <textarea
                      name="answer"
                      rows="4"
                      maxlength="4000"
                      [ngModel]="text()"
                      (ngModelChange)="text.set($event)"
                    ></textarea>
                    <small>Il cliente la legge online e la riceve per email.</small>
                  </label>
                  <div class="row">
                    <button
                      class="btn btn--primary"
                      type="submit"
                      [disabled]="busy() || !text().trim()"
                    >
                      Invia risposta
                    </button>
                    <button class="btn" type="button" [disabled]="busy()" (click)="close(r)">
                      Chiudi richiesta
                    </button>
                  </div>
                </form>
              }
            </article>
          } @else if (list()?.items?.length) {
            <p class="muted empty">Scegli una richiesta per leggerla e rispondere.</p>
          }
        </div>
      }
    </section>
  `,
  styles: `
    .tabs .badge {
      margin-left: 0.3rem;
    }
    .split {
      display: grid;
      grid-template-columns: minmax(16rem, 24rem) minmax(0, 1fr);
      gap: 1rem;
      align-items: start;
    }
    .list {
      padding: 0;
      overflow: hidden;
    }
    .item {
      display: grid;
      gap: 0.2rem;
      width: 100%;
      padding: 0.8rem 1rem;
      border: 0;
      border-bottom: 1px solid var(--color-border);
      background: none;
      color: inherit;
      font: inherit;
      text-align: left;
      cursor: pointer;
    }
    .item:hover {
      background: var(--color-hover);
    }
    .item.selected {
      background: color-mix(in srgb, var(--color-primary) 8%, transparent);
    }
    .line {
      display: flex;
      justify-content: space-between;
      align-items: start;
      gap: 1rem;
    }
    .item strong {
      overflow-wrap: anywhere;
    }
    .item .muted {
      font-size: 0.875rem;
    }
    h2,
    p {
      margin: 0;
    }
    .empty,
    .pager {
      padding: 1rem;
    }
    .message {
      padding: 0.75rem 1rem;
      border-radius: var(--radius);
      background: color-mix(in srgb, var(--color-text) 4%, transparent);
    }
    .message.staff {
      background: color-mix(in srgb, var(--color-primary) 8%, transparent);
    }
    .message p {
      margin-top: 0.25rem;
      white-space: pre-line;
      overflow-wrap: anywhere;
    }
    @media (max-width: 860px) {
      .split {
        grid-template-columns: minmax(0, 1fr);
      }
      /* Su telefono la conversazione sta sopra l'elenco. */
      article {
        order: -1;
      }
    }
  `,
})
export class SupportPage {
  private readonly api = inject(AssistenzaService);
  private readonly session = inject(AuthSession);
  private readonly tenants = inject(TenantStore);

  protected readonly tabs = TABS;
  /** Chi configura il salone o il negozio sceglie a chi arrivano le domande. */
  protected readonly canConfigure = this.session.canAny([
    'LOCATIONS_CONFIGURE',
    'STOREFRONT_MANAGE',
  ]);
  protected readonly labels = STATUS_LABELS;
  protected readonly status = signal<Status | null>('OPEN');
  protected readonly page = signal(0);
  protected readonly list = signal<SupportPageResponse | null>(null);
  protected readonly current = signal<SupportRequestResponse | null>(null);
  protected readonly text = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly pages = computed(() => Math.ceil((this.list()?.total ?? 0) / PAGE_SIZE));
  protected readonly needsTenant = computed(
    () => this.session.superAdmin() && !this.tenants.tenantId(),
  );

  private loading?: Subscription;
  private opening?: Subscription;

  constructor() {
    if (!this.needsTenant()) {
      this.load();
    }
  }

  protected filter(status: Status | null): void {
    this.status.set(status);
    this.current.set(null);
    this.go(0);
  }

  protected go(page: number): void {
    this.page.set(page);
    this.load();
  }

  protected open(id: string): void {
    this.error.set(null);
    this.opening?.unsubscribe();
    this.opening = this.api.supportGet({ id }).subscribe({
      next: (request) => {
        this.text.set('');
        this.current.set(request);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected answer(request: SupportRequestResponse): void {
    this.run(this.api.supportAnswer({ id: request.id, body: { message: this.text() } }), () =>
      this.text.set(''),
    );
  }

  protected close(request: SupportRequestResponse): void {
    this.run(this.api.supportClose({ id: request.id }));
  }

  protected reopen(request: SupportRequestResponse): void {
    this.run(this.api.supportReopen({ id: request.id }));
  }

  private load(): void {
    this.loading?.unsubscribe();
    this.loading = this.api
      .supportSearch({ status: this.status() ?? undefined, page: this.page(), size: PAGE_SIZE })
      .subscribe({
        next: (list) => this.list.set(list),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }

  private run(request: Observable<SupportRequestResponse>, done?: () => void): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.current.set(updated);
        done?.();
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
