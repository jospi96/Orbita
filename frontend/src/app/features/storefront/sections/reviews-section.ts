import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ReviewPageResponse,
  ReviewResponse,
  ReviewSettingsDto,
  ReviewUpdateRequest,
} from '@core/api/generated/models';
import { NegozioOnlineRecensioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Stars } from '@shared/ui/stars/stars';
import { formatDateTime } from '@shared/util/format';

const SIZE = 20;
const STATUS_LABELS: Record<ReviewResponse['status'], string> = {
  PENDING: 'Da approvare',
  PUBLISHED: 'Pubblicata',
  REJECTED: 'Rifiutata',
};

/** Recensioni dei prodotti: approvazione, risposta, scelta per la home e regole. */
@Component({
  selector: 'app-reviews-section',
  imports: [FormsModule, Alert, Stars],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    <div class="card stack">
      <div class="page-header">
        <h2>Recensioni dei clienti</h2>
        <label class="field"
          >Mostra
          <select name="status" [(ngModel)]="status" (ngModelChange)="load(0)">
            <option value="">Tutte</option>
            @for (o of statuses; track o[0]) {
              <option [value]="o[0]">{{ o[1] }}</option>
            }
          </select>
        </label>
      </div>
      @if (page()?.pending; as pending) {
        <p>
          <strong>{{ pending }}</strong>
          {{ pending === 1 ? 'recensione aspetta' : 'recensioni aspettano' }} la tua approvazione.
        </p>
      }
      @for (r of page()?.items; track r.id) {
        <article>
          <div class="head">
            <app-stars [rating]="r.rating" />
            <strong>{{ r.title || r.productTitle }}</strong>
            <span class="badge" [class.badge--danger]="r.status === 'REJECTED'">{{
              labels[r.status]
            }}</span>
            @if (r.showOnHome) {
              <span class="badge">In home</span>
            }
          </div>
          @if (r.body) {
            <p>{{ r.body }}</p>
          }
          <div class="muted">
            {{ r.author }} ({{ r.email }}) · {{ r.productTitle }} · ordine {{ r.orderNumber }} ·
            {{ dateTime(r.submittedAt) }}
          </div>
          @if (r.reply && replying() !== r.id) {
            <p class="reply"><strong>La tua risposta:</strong> {{ r.reply }}</p>
          }
          @if (replying() === r.id) {
            <form class="stack" (ngSubmit)="saveReply(r)">
              <label class="field"
                >Risposta pubblica
                <textarea name="reply" rows="3" maxlength="2000" [(ngModel)]="reply"></textarea>
              </label>
              <div class="actions">
                <button class="btn btn--primary btn--small" type="submit" [disabled]="busy()">
                  Salva la risposta
                </button>
                <button
                  class="btn btn--ghost btn--small"
                  type="button"
                  (click)="replying.set(null)"
                >
                  Annulla
                </button>
              </div>
            </form>
          } @else {
            <div class="actions">
              @if (r.status !== 'PUBLISHED') {
                <button
                  class="btn btn--primary btn--small"
                  type="button"
                  [disabled]="busy()"
                  (click)="change(r, { status: 'PUBLISHED' })"
                >
                  Pubblica
                </button>
              }
              @if (r.status !== 'REJECTED') {
                <button
                  class="btn btn--ghost btn--small"
                  type="button"
                  [disabled]="busy()"
                  (click)="change(r, { status: 'REJECTED' })"
                >
                  {{ r.status === 'PUBLISHED' ? 'Togli dal negozio' : 'Rifiuta' }}
                </button>
              }
              <button class="btn btn--ghost btn--small" type="button" (click)="startReply(r)">
                {{ r.reply ? 'Cambia la risposta' : 'Rispondi' }}
              </button>
              @if (r.status === 'PUBLISHED' && r.body) {
                <button
                  class="btn btn--ghost btn--small"
                  type="button"
                  [disabled]="busy()"
                  (click)="change(r, { showOnHome: !r.showOnHome })"
                >
                  {{ r.showOnHome ? 'Togli dalla home' : 'Mostra in home' }}
                </button>
              }
              <button
                class="btn btn--danger btn--small"
                type="button"
                [disabled]="busy()"
                (click)="remove(r)"
              >
                Elimina
              </button>
            </div>
          }
        </article>
      } @empty {
        <p class="muted">Nessuna recensione.</p>
      }
      @if (page(); as p) {
        @if (p.total > size) {
          <div class="actions">
            <button
              class="btn btn--ghost btn--small"
              type="button"
              [disabled]="p.page === 0"
              (click)="load(p.page - 1)"
            >
              Più recenti
            </button>
            <button
              class="btn btn--ghost btn--small"
              type="button"
              [disabled]="(p.page + 1) * size >= p.total"
              (click)="load(p.page + 1)"
            >
              Più vecchie
            </button>
          </div>
        }
      }
    </div>
    @if (settings(); as s) {
      <form class="card stack" (ngSubmit)="saveSettings(s)" #f="ngForm">
        <h2>Regole</h2>
        <label class="check"
          ><input name="enabled" type="checkbox" [(ngModel)]="s.enabled" /> Chi ha comprato può
          recensire i prodotti</label
        >
        @if (s.enabled) {
          <label class="check"
            ><input name="moderated" type="checkbox" [(ngModel)]="s.moderated" /> Pubblica solo dopo
            la mia approvazione</label
          >
          <label class="field days"
            >Invita a recensire, giorni dopo la consegna (vuoto: nessun invito)
            <input name="requestDays" type="number" min="1" max="60" [(ngModel)]="s.requestDays" />
          </label>
        }
        @if (saved()) {
          <app-alert tone="success">Regole salvate.</app-alert>
        }
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
            Salva
          </button>
        </div>
      </form>
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: 1rem;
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
      align-items: center;
      gap: 0.35rem 0.75rem;
    }
    p {
      margin: 0;
      white-space: pre-line;
    }
    .reply {
      padding-left: 0.75rem;
      border-left: 3px solid var(--color-primary);
    }
    .days input {
      max-width: 8rem;
    }
  `,
})
export class ReviewsSection implements OnInit {
  private readonly api = inject(NegozioOnlineRecensioniService);

  protected readonly size = SIZE;
  protected readonly labels = STATUS_LABELS;
  protected readonly statuses = Object.entries(STATUS_LABELS);
  protected readonly dateTime = formatDateTime;
  protected readonly page = signal<ReviewPageResponse | null>(null);
  protected readonly settings = signal<ReviewSettingsDto | null>(null);
  protected readonly replying = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);
  protected status: ReviewResponse['status'] | '' = '';
  protected reply = '';

  ngOnInit(): void {
    this.load(0);
    this.api.reviewAdminSettings().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (e: unknown) => this.fail(e),
    });
  }

  protected load(page: number): void {
    this.api.reviewAdminList({ page, size: SIZE, status: this.status || undefined }).subscribe({
      next: (result) => this.page.set(result),
      error: (e: unknown) => this.fail(e),
    });
  }

  protected startReply(review: ReviewResponse): void {
    this.reply = review.reply ?? '';
    this.replying.set(review.id);
  }

  protected saveReply(review: ReviewResponse): void {
    this.change(review, { reply: this.reply });
  }

  /** Cambia solo quello che serve: il resto della recensione resta com'era. */
  protected change(review: ReviewResponse, change: Partial<ReviewUpdateRequest>): void {
    const { status, reply, showOnHome } = review;
    this.start();
    this.api
      .reviewAdminUpdate({
        id: review.id,
        body: { status, reply: reply ?? undefined, showOnHome, ...change },
      })
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.replying.set(null);
          this.load(this.page()?.page ?? 0);
        },
        error: (e: unknown) => this.fail(e),
      });
  }

  protected remove(review: ReviewResponse): void {
    this.start();
    this.api.reviewAdminDelete({ id: review.id }).subscribe({
      next: () => {
        this.busy.set(false);
        this.load(this.page()?.page ?? 0);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected saveSettings(settings: ReviewSettingsDto): void {
    this.start();
    const body = { ...settings, requestDays: settings.requestDays || null };
    this.api.reviewAdminUpdateSettings({ body }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.saved.set(true);
        this.settings.set(updated);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private start(): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}
