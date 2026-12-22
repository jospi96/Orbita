import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { AbsenceRequest, AbsenceResponse, LeaveArea } from '@core/api/generated/models';
import { PersonaleAreaPersonaleService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { isoDay } from '@shared/util/format';
import { Observable } from 'rxjs';
import { LEAVE_STATUS, formatHours, hoursLabel, leaveLabel, leavePeriod } from './labels';
import { LeaveForm } from './leave-form';

/** Saldi, richieste e assenze di chi ha fatto l'accesso. */
@Component({
  selector: 'app-my-leave',
  imports: [Alert, Modal, LeaveForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error() && !asking()) {
        <app-alert>{{ error() }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (area(); as a) {
        @if (balances().length) {
          <div class="grid-2">
            @for (b of balances(); track b.name) {
              <div class="card">
                <h2>{{ b.name }}</h2>
                <p class="amount">{{ hours(b.balance.available) }}</p>
                <p class="muted">
                  Circa {{ number(days(b.balance.available)) }} giornate.
                  @if (b.balance.pending) {
                    In attesa {{ hours(b.balance.pending) }}.
                  }
                  A fine anno ne resteranno {{ number(b.balance.yearEnd) }}, se non ne chiedi altre.
                </p>
              </div>
            }
          </div>
        }
        <div class="row">
          <button class="btn btn--primary" type="button" (click)="open()">Nuova richiesta</button>
        </div>
        <div class="card">
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Periodo</th>
                <th scope="col">Motivo</th>
                <th scope="col" class="num">Ore</th>
                <th scope="col">Stato</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (x of a.absences; track x.id) {
                <tr>
                  <td>{{ period(x) }}</td>
                  <td>
                    {{ label(x.type) }}
                    @if (x.note) {
                      <small class="muted">{{ x.note }}</small>
                    }
                  </td>
                  <td class="num">{{ number(x.totalHours) }}</td>
                  <td>
                    <span [class]="statuses[x.status].badge">{{ statuses[x.status].label }}</span>
                    @if (x.reason) {
                      <small class="muted">{{ x.reason }}</small>
                    }
                  </td>
                  <td class="actions">
                    @if (withdrawable(x)) {
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        [disabled]="busy()"
                        (click)="withdraw(x)"
                      >
                        Ritira
                      </button>
                    }
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="5" class="muted">Nessuna assenza ancora.</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
    @if (asking()) {
      <app-modal label="Nuova richiesta" (closed)="asking.set(false)">
        <div class="stack">
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          <app-leave-form
            action="Manda la richiesta"
            sickAction="Comunica la malattia"
            [busy]="busy()"
            (sent)="request($event)"
          />
        </div>
      </app-modal>
    }
  `,
  styles: `
    .amount {
      margin: 0;
      font-size: 1.75rem;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }
    .card p:last-child {
      margin-bottom: 0;
    }
    .num {
      text-align: right;
    }
    td small {
      display: block;
    }
  `,
})
export class MyLeave {
  private readonly api = inject(PersonaleAreaPersonaleService);

  protected readonly statuses = LEAVE_STATUS;
  protected readonly hours = hoursLabel;
  protected readonly number = formatHours;
  protected readonly label = leaveLabel;
  protected readonly period = leavePeriod;
  protected readonly area = signal<LeaveArea | null>(null);
  protected readonly asking = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected readonly balances = computed(() => {
    const area = this.area();
    return [
      { name: 'Ferie', balance: area?.vacation },
      { name: 'Permessi', balance: area?.permit },
    ].flatMap((b) => (b.balance ? [{ name: b.name, balance: b.balance }] : []));
  });

  constructor() {
    this.load();
  }

  protected open(): void {
    this.error.set(null);
    this.notice.set(null);
    this.asking.set(true);
  }

  protected days(hours: number): number {
    return Math.round((hours / (this.area()?.dailyHours || 8)) * 10) / 10;
  }

  protected withdrawable(absence: AbsenceResponse): boolean {
    return (
      absence.status === 'PENDING' ||
      (absence.status === 'APPROVED' && absence.startsOn > isoDay(new Date()))
    );
  }

  protected request(body: AbsenceRequest): void {
    this.run(
      this.api.myAbsenceRequest({ body }),
      body.type === 'SICKNESS'
        ? 'Malattia comunicata al responsabile.'
        : 'Richiesta mandata al responsabile.',
    );
  }

  protected withdraw(absence: AbsenceResponse): void {
    if (confirm(`Ritirare l’assenza ${leavePeriod(absence)}?`)) {
      this.run(this.api.myAbsenceWithdraw({ id: absence.id }), 'Assenza ritirata.');
    }
  }

  private run(request: Observable<AbsenceResponse>, message: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.asking.set(false);
        this.notice.set(message);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.myAbsenceMine().subscribe({
      next: (area) => this.area.set(area),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
