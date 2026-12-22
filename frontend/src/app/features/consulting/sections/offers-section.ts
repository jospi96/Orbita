import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { OfferResponse } from '@core/api/generated/models';
import { ConsulenzaOfferteService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate, formatMoney } from '@shared/util/format';
import { OFFER_STATUS_LABELS, offerBadge, offerLabel } from './labels';
import { OfferEditor } from './offer-editor';

type Status = OfferResponse['status'];

/** Offerte ai clienti: elenco filtrabile ed editor. */
@Component({
  selector: 'app-offers-section',
  imports: [FormsModule, Alert, OfferEditor],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (editing(); as target) {
      <app-offer-editor
        [initial]="target.offer"
        (closed)="close()"
        (openProjects)="openProjects.emit()"
      />
    } @else {
      <div class="stack">
        <div class="head">
          <div class="filters-row">
            <label class="field">
              Cerca
              <input
                type="search"
                placeholder="Numero, cliente o oggetto"
                [ngModel]="query()"
                (ngModelChange)="query.set($event)"
              />
            </label>
            <label class="field">
              Stato
              <select [ngModel]="status()" (ngModelChange)="status.set($event)">
                <option value="">Tutti</option>
                @for (s of statuses; track s) {
                  <option [value]="s">{{ labels[s] }}</option>
                }
              </select>
            </label>
          </div>
          <button class="btn btn--primary" type="button" (click)="editing.set({ offer: null })">
            Nuova offerta
          </button>
        </div>
        <div class="card">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Numero</th>
                <th scope="col">Cliente</th>
                <th scope="col">Oggetto</th>
                <th scope="col" class="num">Totale</th>
                <th scope="col">Valida fino al</th>
                <th scope="col">Stato</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (o of visible(); track o.id) {
                <tr>
                  <td>
                    <strong>{{ o.number }}</strong>
                  </td>
                  <td>{{ o.clientName }}</td>
                  <td>{{ o.title }}</td>
                  <td class="num">{{ money(o.total) }}</td>
                  <td>{{ date(o.validUntil) }}</td>
                  <td>
                    <span [class]="badge(o)">{{ label(o) }}</span>
                  </td>
                  <td class="actions">
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      (click)="editing.set({ offer: o })"
                    >
                      Apri
                    </button>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="7" class="muted">
                    {{ offers().length ? 'Nessuna offerta trovata.' : 'Nessuna offerta ancora.' }}
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </div>
    }
  `,
  styles: `
    .head,
    .filters-row {
      display: flex;
      flex-wrap: wrap;
      gap: 1rem;
      align-items: end;
    }
    .head {
      justify-content: space-between;
    }
    .filters-row .field {
      min-width: 12rem;
    }
    .num {
      text-align: right;
      white-space: nowrap;
    }
  `,
})
export class OffersSection {
  private readonly api = inject(ConsulenzaOfferteService);

  readonly openProjects = output<void>();

  protected readonly labels = OFFER_STATUS_LABELS;
  protected readonly statuses = Object.keys(OFFER_STATUS_LABELS) as Status[];
  protected readonly label = offerLabel;
  protected readonly badge = offerBadge;
  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected readonly offers = signal<OfferResponse[]>([]);
  protected readonly query = signal('');
  protected readonly status = signal<Status | ''>('');
  /** Offerta aperta; `offer` nullo per una nuova. */
  protected readonly editing = signal<{ offer: OfferResponse | null } | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly visible = computed(() => {
    const words = this.query().toLowerCase().split(/\s+/).filter(Boolean);
    return this.offers().filter((o) => {
      const text = [o.number, o.clientName, o.title].join(' ').toLowerCase();
      return (!this.status() || o.status === this.status()) && words.every((w) => text.includes(w));
    });
  });

  constructor() {
    this.load();
  }

  protected close(): void {
    this.editing.set(null);
    this.load();
  }

  private load(): void {
    this.api.offerList().subscribe({
      next: (list) => this.offers.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
