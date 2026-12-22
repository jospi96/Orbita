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
import { PublicHoursResponse } from '@core/api/generated/models';
import { OreDalLinkService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatDate, formatMonth, formatNumber } from '@shared/util/format';

/** Ore di un mese aperte dal link del cliente, che le conferma o dice cosa non torna. */
@Component({
  selector: 'app-public-hours',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (hours(); as h) {
        <header>
          <p class="company">{{ h.companyName }}</p>
          <h1>Ore di {{ month(h.month) }}</h1>
          <p class="muted">Commessa {{ h.project }}, per {{ h.clientName }}</p>
        </header>
        @if (h.status === 'CONFIRMED') {
          <app-alert tone="success">Ore confermate da {{ h.answeredBy }}. Grazie.</app-alert>
        } @else if (h.status === 'DISPUTED') {
          <app-alert tone="info">
            Segnalazione mandata a {{ h.companyName }}: {{ h.note }}
          </app-alert>
        }
        <div class="card scroll">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Giorno</th>
                <th scope="col">Persona</th>
                <th scope="col">Attività</th>
                <th scope="col" class="num">Ore</th>
              </tr>
            </thead>
            <tbody>
              @for (r of h.rows; track $index) {
                <tr>
                  <td>{{ date(r.day) }}</td>
                  <td>{{ r.employeeName }}</td>
                  <td>{{ r.description }}</td>
                  <td class="num">{{ number(r.hours) }}</td>
                </tr>
              }
            </tbody>
          </table>
          <p class="total">
            Totale <strong>{{ number(h.total) }} ore</strong>
          </p>
        </div>
        @if (h.status === 'SENT') {
          <form class="card stack" #f="ngForm" (ngSubmit)="answer(!disputing())">
            <h2>La tua risposta</h2>
            <label class="field">
              Nome e cognome
              <input name="name" required maxlength="150" autocomplete="name" [(ngModel)]="name" />
            </label>
            @if (disputing()) {
              <label class="field">
                Cosa non torna
                <textarea
                  name="note"
                  rows="3"
                  required
                  maxlength="1000"
                  [(ngModel)]="note"
                ></textarea>
              </label>
              <div class="row">
                <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
                  Manda la segnalazione
                </button>
                <button class="btn btn--ghost" type="button" (click)="disputing.set(false)">
                  Torna indietro
                </button>
              </div>
            } @else {
              <div class="row">
                <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
                  Confermo le ore
                </button>
                <button class="btn btn--ghost" type="button" (click)="disputing.set(true)">
                  Qualcosa non torna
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
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
      white-space: nowrap;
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
export class PublicHours {
  private readonly api = inject(OreDalLinkService);

  /** Segreto del link, dalla rotta. */
  readonly token = input.required<string>();

  protected readonly hours = signal<PublicHoursResponse | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly disputing = signal(false);
  protected readonly date = formatDate;
  protected readonly month = formatMonth;
  protected readonly number = formatNumber;
  protected name = '';
  protected note = '';

  constructor() {
    effect(() => {
      const token = this.token();
      untracked(() =>
        this.api.publicHoursGet({ token }).subscribe({
          next: (hours) => {
            this.hours.set(hours);
            this.name = hours.contactName;
          },
          error: () =>
            this.error.set('Il link non è più valido: chiedi all’azienda quello aggiornato.'),
        }),
      );
    });
  }

  protected answer(confirmed: boolean): void {
    this.busy.set(true);
    this.error.set(null);
    const body = {
      confirmed,
      name: this.name.trim(),
      note: confirmed ? undefined : this.note.trim(),
    };
    this.api.publicHoursAnswer({ token: this.token(), body }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.hours.set(updated);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
