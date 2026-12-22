import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  linkedSignal,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { CustomerSupportResponse, OpenSupportRequest } from '@core/api/generated/models';
import { AreaClienteAssistenzaService } from '@core/api/generated/services';
import { Alert } from '@shared/ui/alert/alert';

const STATUS_LABELS = {
  OPEN: 'In attesa di risposta',
  ANSWERED: 'Ti abbiamo risposto',
  CLOSED: 'Chiusa',
} as const satisfies Record<CustomerSupportResponse['status'], string>;

/** Testi del componente: chi lo usa li traduce tutti, se la sua pagina ha piu' lingue. */
export type SupportText =
  | (typeof STATUS_LABELS)[CustomerSupportResponse['status']]
  | 'Assistenza'
  | 'Chiedi assistenza'
  | 'Hai bisogno di aiuto? Scrivici: ti rispondiamo qui e per email.'
  | 'Argomento'
  | "Un'altra domanda"
  | 'Oggetto'
  | 'Messaggio'
  | 'Invia la richiesta'
  | 'Annulla'
  | 'Tu'
  | 'Scrivi un messaggio'
  | 'Invia'
  | 'Ho risolto, chiudi la richiesta'
  | 'Ordine {0}';

/** Qualcosa su cui il cliente puo' chiedere assistenza: un suo ordine o un suo appuntamento. */
export interface SupportSubject {
  topic: 'ORDER' | 'APPOINTMENT';
  reference: string;
  label: string;
}

/** Richieste di assistenza del cliente: quelle aperte con la conversazione, e il modulo per una nuova. */
@Component({
  selector: 'app-customer-support',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card stack" id="assistenza">
      <div class="page-header">
        <h2>{{ t('Assistenza') }}</h2>
        @if (!writing()) {
          <button class="btn btn--small" type="button" (click)="writing.set(true)">
            {{ t('Chiedi assistenza') }}
          </button>
        }
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (writing()) {
        <form class="stack" (ngSubmit)="open()" #f="ngForm">
          @if (subjects().length) {
            <label class="field"
              >{{ t('Argomento') }}
              <select
                name="reference"
                [ngModel]="reference()"
                (ngModelChange)="reference.set($event)"
              >
                @for (s of subjects(); track s.reference) {
                  <option [value]="s.reference">{{ s.label }}</option>
                }
                <option value="">{{ t("Un'altra domanda") }}</option>
              </select>
            </label>
          }
          <label class="field"
            >{{ t('Oggetto') }}
            <input name="subject" required maxlength="200" [(ngModel)]="subject"
          /></label>
          <label class="field"
            >{{ t('Messaggio') }}
            <textarea
              name="message"
              rows="4"
              required
              maxlength="4000"
              [(ngModel)]="message"
            ></textarea>
          </label>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
              {{ t('Invia la richiesta') }}
            </button>
            <button class="btn btn--ghost" type="button" (click)="writing.set(false)">
              {{ t('Annulla') }}
            </button>
          </div>
        </form>
      } @else if (requests()?.length === 0) {
        <p class="muted">
          {{ t('Hai bisogno di aiuto? Scrivici: ti rispondiamo qui e per email.') }}
        </p>
      }
      @for (r of requests(); track r.id) {
        <details [open]="r.id === expanded()">
          <summary>
            <span>
              <strong>{{ r.subject }}</strong>
              <span class="muted"
                >{{ r.number }}
                @if (r.referenceLabel) {
                  · {{ about(r) }}
                }
              </span>
            </span>
            <span class="badge" [class.badge--success]="r.status === 'ANSWERED'">{{
              t(statusLabels[r.status])
            }}</span>
          </summary>
          <div class="stack talk">
            @for (m of r.messages; track $index) {
              <div class="message" [class.staff]="m.fromStaff">
                <div class="muted">
                  {{ m.fromStaff ? m.authorName : t('Tu') }} · {{ when(m.sentAt) }}
                </div>
                <p>{{ m.body }}</p>
              </div>
            }
            @if (r.status !== 'CLOSED') {
              <form class="stack" (ngSubmit)="write(r)">
                <textarea
                  rows="2"
                  maxlength="4000"
                  [name]="'answer-' + r.id"
                  [attr.aria-label]="t('Scrivi un messaggio')"
                  [placeholder]="t('Scrivi un messaggio')"
                  [(ngModel)]="answers[r.id]"
                ></textarea>
                <div class="row">
                  <button
                    class="btn btn--small btn--primary"
                    type="submit"
                    [disabled]="busy() || !answers[r.id]?.trim()"
                  >
                    {{ t('Invia') }}
                  </button>
                  <button
                    class="btn btn--small btn--ghost"
                    type="button"
                    [disabled]="busy()"
                    (click)="close(r)"
                  >
                    {{ t('Ho risolto, chiudi la richiesta') }}
                  </button>
                </div>
              </form>
            }
          </div>
        </details>
      }
    </section>
  `,
  styles: `
    .page-header {
      margin: 0;
    }
    h2 {
      margin: 0;
    }
    details {
      border-top: 1px solid var(--color-border);
      padding-top: 0.75rem;
    }
    summary {
      display: flex;
      justify-content: space-between;
      align-items: start;
      gap: 1rem;
      cursor: pointer;
    }
    summary strong {
      display: block;
    }
    .talk {
      margin-top: 0.75rem;
    }
    .message {
      padding: 0.6rem 0.8rem;
      border-radius: var(--radius);
      background: color-mix(in srgb, var(--color-text) 4%, transparent);
    }
    .message.staff {
      background: color-mix(in srgb, var(--color-primary) 8%, transparent);
    }
    .message p {
      margin: 0.2rem 0 0;
      white-space: pre-line;
      overflow-wrap: anywhere;
    }
  `,
})
export class CustomerSupport implements OnInit {
  private readonly api = inject(AreaClienteAssistenzaService);

  /** Segreto della sessione del cliente. */
  readonly session = input.required<string>();
  readonly subjects = input<SupportSubject[]>([]);
  /** Ordine o appuntamento da cui si arriva: il modulo si apre gia' su quello. */
  readonly selected = input<string>();
  readonly language = input('it');
  readonly translate = input<(text: SupportText, ...values: string[]) => string>(fill);
  readonly problem = input.required<(error: unknown) => string>();

  protected readonly statusLabels = STATUS_LABELS;
  protected readonly requests = signal<CustomerSupportResponse[] | null>(null);
  protected readonly expanded = signal<string | null>(null);
  protected readonly writing = linkedSignal(() => !!this.selected());
  protected readonly reference = linkedSignal(
    () => this.subjects().find((s) => s.reference === this.selected())?.reference ?? '',
  );
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected subject = '';
  protected message = '';
  protected answers: Record<string, string> = {};

  private readonly dates = computed(
    () => new Intl.DateTimeFormat(this.language(), { dateStyle: 'medium', timeStyle: 'short' }),
  );

  ngOnInit(): void {
    this.api.customerSupportMine(this.header()).subscribe({
      next: (requests) => this.requests.set(requests),
      error: (e: unknown) => this.error.set(this.problem()(e)),
    });
  }

  protected t(text: SupportText, ...values: string[]): string {
    return this.translate()(text, ...values);
  }

  protected when(iso: string): string {
    return this.dates().format(new Date(iso));
  }

  protected about(request: CustomerSupportResponse): string {
    const label = request.referenceLabel ?? '';
    return request.topic === 'ORDER' ? this.t('Ordine {0}', label.replace(/^Ordine /, '')) : label;
  }

  protected open(): void {
    const chosen = this.subjects().find((s) => s.reference === this.reference());
    const body: OpenSupportRequest = {
      topic: chosen?.topic ?? 'OTHER',
      reference: chosen?.reference,
      subject: this.subject,
      message: this.message,
      language: this.language(),
    };
    this.run(this.api.customerSupportOpen({ ...this.header(), body }), () => {
      this.writing.set(false);
      this.subject = '';
      this.message = '';
    });
  }

  protected write(request: CustomerSupportResponse): void {
    const { id } = request;
    const body = { message: this.answers[id] };
    this.run(this.api.customerSupportWrite({ ...this.header(), id, body }), () => {
      this.answers[id] = '';
    });
  }

  protected close(request: CustomerSupportResponse): void {
    this.run(this.api.customerSupportClose({ ...this.header(), id: request.id }));
  }

  private header() {
    return { 'X-Shop-Account': this.session() };
  }

  private run(request: Observable<CustomerSupportResponse>, done?: () => void): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.requests.update((all) => [updated, ...(all ?? []).filter((r) => r.id !== updated.id)]);
        this.expanded.set(updated.id);
        done?.();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(this.problem()(e));
      },
    });
  }
}

/** Testo italiano con i valori al posto di `{0}`. */
function fill(text: SupportText, ...values: string[]): string {
  return text.replace(/\{(\d)\}/g, (_, i: string) => values[Number(i)] ?? '');
}
