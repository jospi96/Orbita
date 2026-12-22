import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ClientContactDto, HoursConfirmationResponse } from '@core/api/generated/models';
import { ConsulenzaFattureService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDateTime, formatMonth, formatNumber } from '@shared/util/format';

const BADGES: Record<NonNullable<HoursConfirmationResponse['status']>, string> = {
  SENT: 'badge badge--warning',
  CONFIRMED: 'badge badge--success',
  DISPUTED: 'badge badge--danger',
};
const LABELS: Record<NonNullable<HoursConfirmationResponse['status']>, string> = {
  SENT: 'In attesa',
  CONFIRMED: 'Confermate',
  DISPUTED: 'Contestate',
};

/** Conferma delle ore di una commessa in un mese: stato, risposta del cliente e invio. */
@Component({
  selector: 'app-hours-confirmation',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let c = confirmation();
    <div class="box">
      <div class="head">
        <div>
          Ore di {{ month(c.month) }}, {{ c.project }}: {{ number(c.hours) }}
          @if (c.status; as status) {
            <span [class]="badges[status]">{{ labels[status] }}</span>
          }
          <small class="muted">{{ detail() }}</small>
          @if (c.note) {
            <small>«{{ c.note }}»</small>
          }
        </div>
        <div class="row">
          @if (c.link && c.status === 'SENT') {
            <a class="btn btn--small btn--ghost" [href]="c.link" target="_blank" rel="noopener">
              Apri la pagina del cliente
            </a>
          }
          @if (c.status !== 'CONFIRMED' && !open()) {
            <button class="btn btn--small" type="button" (click)="start()">
              {{ c.status ? 'Manda di nuovo' : 'Chiedi la conferma' }}
            </button>
          }
        </div>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (open()) {
        <div class="grid-2">
          <label class="field">
            Nome del referente
            <input
              name="contactName"
              maxlength="150"
              [ngModelOptions]="{ standalone: true }"
              [(ngModel)]="name"
            />
          </label>
          <label class="field">
            Email
            <input
              type="email"
              maxlength="254"
              [ngModelOptions]="{ standalone: true }"
              [(ngModel)]="email"
            />
          </label>
        </div>
        @if (contacts().length > 1) {
          <div class="row">
            @for (contact of contacts(); track $index) {
              <button class="btn btn--small btn--ghost" type="button" (click)="use(contact)">
                {{ contact.name }}
              </button>
            }
          </div>
        }
        <div class="row">
          <button
            class="btn btn--primary btn--small"
            type="button"
            [disabled]="busy() || !name().trim() || !email().trim()"
            (click)="send()"
          >
            Manda le ore al cliente
          </button>
          <button class="btn btn--ghost btn--small" type="button" (click)="open.set(false)">
            Annulla
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    .box {
      display: grid;
      gap: 0.75rem;
      padding: 0.75rem 1rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius, 8px);
    }
    .head {
      display: flex;
      flex-wrap: wrap;
      gap: 0.75rem;
      align-items: center;
      justify-content: space-between;
    }
    small {
      display: block;
    }
  `,
})
export class HoursConfirmation {
  private readonly api = inject(ConsulenzaFattureService);

  readonly confirmation = input.required<HoursConfirmationResponse>();
  /** Referenti del cliente con un'email. */
  readonly contacts = input.required<readonly ClientContactDto[]>();
  readonly sent = output<void>();

  protected readonly open = signal(false);
  protected readonly name = signal('');
  protected readonly email = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly badges = BADGES;
  protected readonly labels = LABELS;
  protected readonly month = formatMonth;
  protected readonly number = formatNumber;

  protected readonly detail = computed(() => {
    const c = this.confirmation();
    if (c.answeredBy) {
      return `Ha risposto ${c.answeredBy}.`;
    }
    return c.sentAt ? `Mandate a ${c.contactEmail} il ${formatDateTime(c.sentAt)}.` : '';
  });

  protected start(): void {
    const { contactName, contactEmail } = this.confirmation();
    const first = this.contacts().at(0);
    this.name.set(contactName ?? first?.name ?? '');
    this.email.set(contactEmail ?? first?.email ?? '');
    this.open.set(true);
  }

  protected use(contact: ClientContactDto): void {
    this.name.set(contact.name);
    this.email.set(contact.email ?? '');
  }

  protected send(): void {
    this.busy.set(true);
    this.error.set(null);
    const { projectId, month } = this.confirmation();
    const body = {
      projectId,
      month,
      contactName: this.name().trim(),
      contactEmail: this.email().trim(),
    };
    this.api.consultingInvoiceAskConfirmation({ body }).subscribe({
      next: () => {
        this.busy.set(false);
        this.open.set(false);
        this.sent.emit();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
