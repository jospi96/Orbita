import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  linkedSignal,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, Subscription } from 'rxjs';
import { CustomerSupportResponse } from '@core/api/generated/models';
import { AreaClienteDomandeService } from '@core/api/generated/services';
import { problemCode } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { Alert } from '@shared/ui/alert/alert';

/** Ogni quanto si guarda se lo staff ha risposto, con la pagina in vista. */
const REFRESH_MS = 15_000;

/** Testi della chat: chi la usa li traduce tutti, se la sua pagina ha piu' lingue. */
export type QuestionsText =
  | 'Domande'
  | 'Ciao! Hai una domanda? Scrivici: ti rispondiamo qui e per email.'
  | 'Nome'
  | 'Email'
  | 'La tua domanda'
  | 'Usiamo nome ed email solo per risponderti.'
  | 'Invia'
  | 'Tu'
  | 'Scrivi un messaggio'
  | 'Domanda ricevuta. Ti rispondiamo qui e per email a {0}.'
  | 'Questa conversazione è chiusa.'
  | 'Questo link non è più valido.'
  | 'Nuova domanda';

/** Chi scrive, se e' entrato con il suo account. */
export interface QuestionsCustomer {
  name: string;
  email: string;
}

/** Domande dalla home, in forma di chat: non serve un account, bastano nome ed email. */
@Component({
  selector: 'app-questions-chat',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card chat" id="domande" [attr.aria-label]="t('Domande')">
      <header>
        <h2>{{ t('Domande') }}</h2>
        @if (talk()) {
          <button class="btn btn--small btn--ghost" type="button" (click)="startOver()">
            {{ t('Nuova domanda') }}
          </button>
        }
      </header>
      <div class="messages" #messages role="log" tabindex="0" [attr.aria-label]="t('Domande')">
        <div class="bubble staff">
          <p>{{ t('Ciao! Hai una domanda? Scrivici: ti rispondiamo qui e per email.') }}</p>
        </div>
        @for (m of talk()?.messages; track $index) {
          <div class="bubble" [class.staff]="m.fromStaff">
            <p>{{ m.body }}</p>
            <small>{{ m.fromStaff ? m.authorName : t('Tu') }} · {{ when(m.sentAt) }}</small>
          </div>
        }
        @if (sentTo(); as email) {
          <p class="note" role="status">
            {{ t('Domanda ricevuta. Ti rispondiamo qui e per email a {0}.', email) }}
          </p>
        }
        @if (talk()?.status === 'CLOSED') {
          <p class="note">{{ t('Questa conversazione è chiusa.') }}</p>
        }
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (talk()?.status !== 'CLOSED') {
        <form (ngSubmit)="send()" #f="ngForm">
          @if (!token() && !customer()) {
            <div class="who">
              <label class="field"
                >{{ t('Nome') }}
                <input
                  name="name"
                  autocomplete="name"
                  required
                  maxlength="200"
                  [(ngModel)]="name"
                />
              </label>
              <label class="field"
                >{{ t('Email') }}
                <input
                  name="email"
                  type="email"
                  autocomplete="email"
                  required
                  email
                  maxlength="200"
                  [(ngModel)]="email"
                />
              </label>
            </div>
          }
          <div class="write">
            <textarea
              name="message"
              rows="2"
              required
              maxlength="4000"
              [attr.aria-label]="token() ? t('Scrivi un messaggio') : t('La tua domanda')"
              [placeholder]="token() ? t('Scrivi un messaggio') : t('La tua domanda')"
              [(ngModel)]="message"
            ></textarea>
            <button
              class="btn btn--primary"
              type="submit"
              [disabled]="busy() || !f.valid || !message.trim()"
            >
              {{ t('Invia') }}
            </button>
          </div>
          @if (!token() && !customer()) {
            <small class="muted">{{ t('Usiamo nome ed email solo per risponderti.') }}</small>
          }
        </form>
      }
    </section>
  `,
  styles: `
    .chat {
      display: grid;
      gap: 1rem;
      max-width: 44rem;
      margin-inline: auto;
    }
    header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1rem;
    }
    h2,
    p {
      margin: 0;
    }
    .messages {
      display: flex;
      flex-direction: column;
      gap: 0.6rem;
      max-height: 24rem;
      overflow-y: auto;
    }
    .bubble {
      align-self: flex-end;
      max-width: 85%;
      padding: 0.6rem 0.9rem;
      border-radius: calc(var(--radius) * 1.5);
      border-bottom-right-radius: 2px;
      background: color-mix(in srgb, var(--color-primary) 14%, var(--color-surface));
    }
    .bubble.staff {
      align-self: flex-start;
      border-bottom-right-radius: calc(var(--radius) * 1.5);
      border-bottom-left-radius: 2px;
      background: color-mix(in srgb, var(--color-text) 6%, var(--color-surface));
    }
    .bubble p {
      white-space: pre-line;
      overflow-wrap: anywhere;
    }
    .bubble small,
    .note {
      color: var(--color-muted);
      font-size: 0.8125rem;
    }
    .note {
      text-align: center;
    }
    form {
      display: grid;
      gap: 0.75rem;
    }
    .who {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
      gap: 0.75rem;
    }
    .write {
      display: flex;
      align-items: end;
      gap: 0.6rem;
    }
    .write textarea {
      flex: 1;
      min-width: 0;
      resize: vertical;
    }
  `,
})
export class QuestionsChat {
  private readonly api = inject(AreaClienteDomandeService);
  private readonly tenants = inject(TenantStore);

  /** Cliente entrato con il suo account: non gli si chiedono nome ed email. */
  readonly customer = input<QuestionsCustomer | null>(null);
  /** Segreto della sessione del cliente. */
  readonly session = input<string | null>(null);
  /** Segreto dal link dell'email; senza, si riprende la conversazione aperta in questo browser. */
  readonly link = input<string>();
  readonly language = input('it');
  readonly translate = input<(text: QuestionsText, ...values: string[]) => string>(fill);
  readonly problem = input.required<(error: unknown) => string>();

  /** Ogni azienda e ogni account ha la sua conversazione: su un computer condiviso non si mescolano. */
  private readonly storageKey = computed(
    () => `orbita.questions.${this.tenants.tenantId()}.${this.customer()?.email ?? 'guest'}`,
  );
  protected readonly token = linkedSignal(
    () => this.link() ?? localStorage.getItem(this.storageKey()),
  );
  protected readonly talk = signal<CustomerSupportResponse | null>(null);
  protected readonly sentTo = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected name = '';
  protected email = '';
  protected message = '';

  private readonly messages = viewChild.required<ElementRef<HTMLElement>>('messages');
  private readonly times = computed(
    () => new Intl.DateTimeFormat(this.language(), { dateStyle: 'short', timeStyle: 'short' }),
  );
  private loading?: Subscription;

  constructor() {
    effect(() => {
      const token = this.token();
      untracked(() => {
        if (!token) {
          this.loading?.unsubscribe();
          this.talk.set(null);
        } else if (!this.busy()) {
          this.load(token);
        }
      });
    });
    // L'ultimo messaggio resta in vista.
    effect(() => {
      if (this.talk()) {
        const el = this.messages().nativeElement;
        setTimeout(() => (el.scrollTop = el.scrollHeight));
      }
    });
    const timer = setInterval(() => {
      const token = this.token();
      if (token && !document.hidden && !this.busy() && this.talk()?.status !== 'CLOSED') {
        this.load(token);
      }
    }, REFRESH_MS);
    inject(DestroyRef).onDestroy(() => {
      clearInterval(timer);
      this.loading?.unsubscribe();
    });
  }

  protected t(text: QuestionsText, ...values: string[]): string {
    return this.translate()(text, ...values);
  }

  protected when(iso: string): string {
    return this.times().format(new Date(iso));
  }

  protected send(): void {
    const message = this.message.trim();
    if (!message || this.busy()) {
      return;
    }
    const token = this.token();
    if (token) {
      this.run(this.api.questionWrite({ token, body: { message } }), (talk) => this.show(talk));
      return;
    }
    const customer = this.customer();
    const email = customer?.email ?? this.email.trim();
    const body = {
      name: customer?.name ?? this.name.trim(),
      email,
      message,
      language: this.language(),
    };
    const header = { 'X-Shop-Account': (customer && this.session()) || undefined };
    this.run(this.api.questionOpen({ ...header, body }), (opened) => {
      localStorage.setItem(this.storageKey(), opened.token);
      this.token.set(opened.token);
      this.show(opened.conversation);
      this.sentTo.set(email);
    });
  }

  protected startOver(): void {
    localStorage.removeItem(this.storageKey());
    this.sentTo.set(null);
    this.error.set(null);
    this.token.set(null);
  }

  private show(talk: CustomerSupportResponse): void {
    this.message = '';
    this.sentTo.set(null);
    this.talk.set(talk);
  }

  private load(token: string): void {
    this.loading?.unsubscribe();
    this.loading = this.api.questionGet({ token }).subscribe({
      next: (talk) => {
        // Un aggiornamento senza messaggi nuovi non deve spostare chi sta rileggendo.
        const shown = this.talk();
        if (
          shown?.id !== talk.id ||
          shown.status !== talk.status ||
          shown.messages.length !== talk.messages.length
        ) {
          this.sentTo.set(null);
          this.talk.set(talk);
        }
      },
      error: (e: unknown) => {
        // Il controllo periodico riprova da solo; un link che non c'e' piu' riparte da una domanda nuova.
        if (problemCode(e) === 'RESOURCE_NOT_FOUND') {
          this.startOver();
          if (this.link()) {
            this.error.set(this.t('Questo link non è più valido.'));
          }
        }
      },
    });
  }

  private run<T>(request: Observable<T>, done: (result: T) => void): void {
    this.loading?.unsubscribe();
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (result) => {
        done(result);
        this.busy.set(false);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(this.problem()(e));
      },
    });
  }
}

/** Testo italiano con i valori al posto di `{0}`. */
function fill(text: QuestionsText, ...values: string[]): string {
  return text.replace(/\{(\d)\}/g, (_, i: string) => values[Number(i)] ?? '');
}
