import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PublicOfferResponse } from '@core/api/generated/models';
import { OffertaDalLinkService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { formatDate, formatMoney } from '@shared/util/format';
import { optional, quantityLabel } from './sections/labels';

/** Offerta aperta dal link del cliente, che la legge e risponde senza un account. */
@Component({
  selector: 'app-public-offer',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (offer(); as o) {
        <header>
          <p class="company">{{ o.companyName }}</p>
          <h1>{{ o.title }}</h1>
          <p class="muted">Offerta {{ o.number }} per {{ o.clientName }}, {{ o.contactName }}</p>
        </header>
        @if (o.status === 'ACCEPTED') {
          <app-alert tone="success">
            Offerta accettata. {{ o.companyName }} ha ricevuto la conferma.
          </app-alert>
        } @else if (o.status === 'DECLINED') {
          <app-alert tone="info"
            >Offerta rifiutata. {{ o.companyName }} è stata avvisata.</app-alert
          >
        } @else if (o.expired) {
          <app-alert tone="info">
            L’offerta è scaduta il {{ date(o.validUntil) }}: chiedi a {{ o.companyName }} di
            rinnovarla.
          </app-alert>
        }
        @if (o.message) {
          <p class="text">{{ o.message }}</p>
        }
        <div class="card">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Attività</th>
                <th scope="col" class="num">Quantità</th>
                <th scope="col" class="num">Tariffa</th>
                <th scope="col" class="num">Totale</th>
              </tr>
            </thead>
            <tbody>
              @for (l of o.lines; track $index) {
                <tr>
                  <td>
                    {{ l.description }}
                    @if (l.employeeName) {
                      <small class="muted">{{ l.employeeName }}</small>
                    }
                  </td>
                  <td class="num">{{ quantity(l) }}</td>
                  <td class="num">{{ money(l.rate) }}</td>
                  <td class="num">{{ money(l.total) }}</td>
                </tr>
              }
            </tbody>
          </table>
          <p class="total">
            Totale, IVA esclusa <strong>{{ money(o.total) }}</strong>
          </p>
        </div>
        <dl class="details">
          @if (o.startsOn) {
            <dt>Inizio</dt>
            <dd>{{ date(o.startsOn) }}</dd>
          }
          @if (o.endsOn) {
            <dt>Fine</dt>
            <dd>{{ date(o.endsOn) }}</dd>
          }
          <dt>Pagamento</dt>
          <dd>{{ o.payment }}</dd>
          <dt>Valida fino al</dt>
          <dd>{{ date(o.validUntil) }}</dd>
        </dl>
        @if (o.terms) {
          <section>
            <h2>Condizioni</h2>
            <p class="text">{{ o.terms }}</p>
          </section>
        }
        <div>
          <button class="btn" type="button" (click)="download()">Scarica il PDF</button>
        </div>
        @if (o.status === 'SENT' && !o.expired) {
          <form class="card stack" #f="ngForm" (ngSubmit)="answer(o, true)">
            <h2>La tua risposta</h2>
            <label class="field">
              Nome e cognome
              <input name="name" required maxlength="150" autocomplete="name" [(ngModel)]="name" />
            </label>
            @if (declining()) {
              <label class="field">
                Motivo, se vuoi
                <textarea name="reason" rows="3" maxlength="1000" [(ngModel)]="reason"></textarea>
              </label>
              <div class="row">
                <button
                  class="btn btn--danger"
                  type="button"
                  [disabled]="busy() || f.invalid"
                  (click)="answer(o, false)"
                >
                  Conferma il rifiuto
                </button>
                <button class="btn btn--ghost" type="button" (click)="declining.set(false)">
                  Torna indietro
                </button>
              </div>
            } @else {
              <div class="row">
                <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
                  Accetta l’offerta
                </button>
                <button class="btn btn--ghost" type="button" (click)="declining.set(true)">
                  Rifiuta
                </button>
              </div>
            }
          </form>
        }
      }
    </main>
  `,
  styles: `
    main {
      width: min(48rem, 100%);
      margin: 0 auto;
      padding: 2rem 1rem 4rem;
      gap: 1.5rem;
    }
    h1 {
      margin: 0.25rem 0;
    }
    h2 {
      margin: 0 0 0.5rem;
      font-size: 1.0625rem;
    }
    header p {
      margin: 0;
    }
    .company {
      font-weight: 600;
      color: var(--color-primary);
    }
    .text {
      margin: 0;
      white-space: pre-line;
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
    td small {
      display: block;
    }
    .total {
      margin: 1rem 0 0;
      text-align: right;
    }
    .total strong {
      margin-left: 0.75rem;
      font-size: 1.125rem;
    }
  `,
})
export class PublicOffer {
  private readonly api = inject(OffertaDalLinkService);
  private readonly downloads = inject(Downloads);

  /** Segreto del link, dalla rotta. */
  readonly token = input.required<string>();

  protected readonly offer = signal<PublicOfferResponse | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly declining = signal(false);
  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected readonly quantity = quantityLabel;
  protected name = '';
  protected reason = '';

  constructor() {
    effect(() => {
      const token = this.token();
      untracked(() =>
        this.api.publicOfferGet({ token }).subscribe({
          next: (offer) => {
            this.offer.set(offer);
            this.name = offer.contactName;
          },
          error: () =>
            this.error.set('Il link non è più valido: chiedi all’azienda l’offerta aggiornata.'),
        }),
      );
    });
  }

  protected answer(offer: PublicOfferResponse, accepted: boolean): void {
    this.busy.set(true);
    this.error.set(null);
    const body = {
      revision: offer.revision,
      accepted,
      name: this.name.trim(),
      reason: accepted ? undefined : optional(this.reason),
    };
    this.api.publicOfferAnswer({ token: this.token(), body }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.offer.set(updated);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  protected download(): void {
    this.downloads
      .save(OffertaDalLinkService.PublicOfferPdfPath.replace('{token}', this.token()))
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }
}
