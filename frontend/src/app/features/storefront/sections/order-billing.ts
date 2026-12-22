import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { OrderBillingStatus, OrderResponse, RecipientDto } from '@core/api/generated/models';
import { FatturazioneService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import {
  cleanRecipient,
  emptyRecipient,
  RecipientForm,
} from '@shared/components/recipient-form/recipient-form';
import { Alert } from '@shared/ui/alert/alert';
import { SDI_STATUS_LABELS } from '@shared/util/billing-labels';
import { timer } from 'rxjs';

/** Fattura o corrispettivo di un ordine incassato, con la fattura chiesta dopo l'acquisto. */
@Component({
  selector: 'app-order-billing',
  imports: [FormsModule, Alert, RecipientForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (status(); as s) {
      <div class="card stack">
        <h3>Documento fiscale</h3>
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (s.invoice; as invoice) {
          <p>
            Fattura <strong>{{ invoice.number }}</strong> a {{ invoice.recipientName }} ·
            {{ sdi[invoice.sdiStatus] }}
          </p>
        } @else {
          <p>
            {{
              s.receipt
                ? 'Nei corrispettivi.'
                : 'Non ancora registrato: se resta così, controlla i dati fiscali e i corrispettivi in Fatturazione.'
            }}
          </p>
          @if (s.issue) {
            <app-alert>{{ s.issue }}</app-alert>
          }
          @if (canIssue && !draft()) {
            <div>
              <button class="btn btn--ghost" type="button" (click)="start()">Emetti fattura</button>
            </div>
          }
        }
        @if (draft(); as recipient) {
          <form class="stack" #form="ngForm" (ngSubmit)="form.valid && issue(recipient)">
            @if (s.receipt) {
              <p class="muted">Il corrispettivo di questo ordine viene stornato da solo.</p>
            }
            <app-recipient-form [value]="recipient" />
            <div class="row">
              <button class="btn btn--primary" type="submit" [disabled]="busy() || form.invalid">
                Emetti fattura
              </button>
              <button class="btn btn--ghost" type="button" (click)="draft.set(null)">
                Annulla
              </button>
            </div>
          </form>
        }
      </div>
    }
  `,
  styles: `
    :host {
      display: block;
      margin-top: 1rem;
    }
  `,
})
export class OrderBilling {
  private readonly api = inject(FatturazioneService);
  private readonly destroyed = inject(DestroyRef);
  protected readonly canIssue = inject(AuthSession).can('INVOICES_MANAGE');

  readonly order = input.required<OrderResponse>();

  protected readonly status = signal<OrderBillingStatus | null>(null);
  protected readonly draft = signal<RecipientDto | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly sdi = SDI_STATUS_LABELS;

  constructor() {
    effect(() => {
      const { id } = this.order();
      untracked(() => {
        this.draft.set(null);
        this.load(id);
      });
    });
  }

  protected start(): void {
    const { invoice, shippingAddress, firstName, lastName } = this.order();
    const empty = emptyRecipient();
    this.draft.set(
      invoice
        ? { ...invoice, address: { ...invoice.address } }
        : {
            ...empty,
            name: `${firstName} ${lastName}`.trim(),
            address: { ...(shippingAddress ?? empty.address) },
          },
    );
  }

  protected issue(recipient: RecipientDto): void {
    this.busy.set(true);
    this.error.set(null);
    this.api
      .billingIssue({
        body: { orderNumber: this.order().number, recipient: cleanRecipient(recipient) },
      })
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.draft.set(null);
          this.load(this.order().id);
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }

  /** Il documento nasce subito dopo l'incasso, non insieme: se non c'e' ancora si rilegge una volta. */
  private load(orderId: string, again = true): void {
    this.api.billingOfOrder({ orderId }).subscribe({
      next: (status) => {
        this.status.set(status);
        if (again && !status.invoice && !status.receipt && !status.issue) {
          timer(2000)
            .pipe(takeUntilDestroyed(this.destroyed))
            .subscribe(() => this.load(orderId, false));
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
