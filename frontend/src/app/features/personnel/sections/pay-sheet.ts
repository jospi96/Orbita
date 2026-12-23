import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, forkJoin } from 'rxjs';
import {
  AgreementResponse,
  ContractRequest,
  ContractResponse,
  EmployeeResponse,
  PaySheetResponse,
} from '@core/api/generated/models';
import {
  PersonaleContrattiNazionaliService,
  PersonaleStipendiService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { formatDate, formatMoney, isoDay } from '@shared/util/format';
import { levelsOf, minimumOn } from './minimums';

/** Contratti di una persona, dal più recente, e costo per l'azienda con quello di oggi. */
@Component({
  selector: 'app-pay-sheet',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal
      [label]="employee().firstName + ' ' + employee().lastName + ': contratto e costo'"
      (closed)="closed.emit()"
    >
      <div class="stack">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (sheet(); as s) {
          @if (s.cost; as c) {
            <dl class="cost">
              <div>
                <dt>Costo orario</dt>
                <dd>{{ money(c.hourlyCost) }}</dd>
              </div>
              <div>
                <dt>Costo a giornata</dt>
                <dd>{{ money(c.dailyCost) }}</dd>
              </div>
              @if (c.annualCost !== null) {
                <div>
                  <dt>Costo annuo</dt>
                  <dd>{{ money(c.annualCost) }}</dd>
                </div>
                <div>
                  <dt>Lordo mensile</dt>
                  <dd>{{ money(c.monthlyGross ?? 0) }}</dd>
                </div>
                <div>
                  <dt>Lordo annuo</dt>
                  <dd>{{ money(c.annualGross ?? 0) }}</dd>
                </div>
                <div>
                  <dt>Ore lavorabili l’anno</dt>
                  <dd>{{ c.workableHours }}</dd>
                </div>
              }
            </dl>
            @if (c.annualCost !== null) {
              <p class="muted note">
                Stima: contributi {{ money(c.contributions ?? 0) }} e TFR
                {{ money(c.severance ?? 0) }} compresi. I parametri sono in Costo del lavoro.
              </p>
            }
          }
          <table class="table">
            <thead>
              <tr>
                <th scope="col">Periodo</th>
                <th scope="col">Condizioni</th>
                <th scope="col"><span class="visually-hidden">Azioni</span></th>
              </tr>
            </thead>
            <tbody>
              @for (c of s.contracts; track c.id) {
                <tr>
                  <td>
                    Dal {{ date(c.startsOn) }}
                    {{ c.endsOn ? 'al ' + date(c.endsOn) : '' }}
                    @if (c.current) {
                      <span class="badge badge--success">In corso</span>
                    }
                    @if (c.seniority; as x) {
                      <small class="muted">
                        Scatti di anzianità {{ x.steps }} di {{ x.maxSteps
                        }}{{
                          x.nextOn
                            ? ', il prossimo dal ' +
                              date(x.nextOn) +
                              ' (' +
                              money(x.stepAmount) +
                              ')'
                            : ''
                        }}
                      </small>
                      @if (x.due > c.seniorityPay) {
                        <span class="badge badge--warning">
                          Scatti da aggiornare: {{ money(x.due) }}
                        </span>
                      }
                    }
                  </td>
                  <td>
                    @if (c.dailyRate !== null) {
                      {{ money(c.dailyRate) }} a giornata
                    } @else {
                      {{ money(c.basePay + c.seniorityPay + c.superminimum) }} al mese
                      <small class="muted">
                        {{ c.agreementName }}, {{ c.level
                        }}{{
                          c.partTimePercent < 100 ? ', part-time ' + c.partTimePercent + '%' : ''
                        }}
                      </small>
                    }
                  </td>
                  <td class="actions">
                    @if (deleting() === c.id) {
                      <button
                        class="btn btn--danger btn--small"
                        type="button"
                        [disabled]="busy()"
                        (click)="remove(c)"
                      >
                        Conferma
                      </button>
                      <button
                        class="btn btn--ghost btn--small"
                        type="button"
                        (click)="deleting.set(null)"
                      >
                        Annulla
                      </button>
                    } @else {
                      <button class="btn btn--ghost btn--small" type="button" (click)="edit(c)">
                        Correggi
                      </button>
                      <button
                        class="btn btn--danger btn--small"
                        type="button"
                        (click)="deleting.set(c.id)"
                      >
                        Elimina
                      </button>
                    }
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="3" class="muted">Nessun contratto.</td>
                </tr>
              }
            </tbody>
          </table>
          @if (draft(); as d) {
            <form class="stack" (ngSubmit)="save(d.id)" #f="ngForm">
              <h3>{{ d.id ? 'Correggi il contratto' : 'Nuovo contratto' }}</h3>
              <div class="grid-2">
                <label class="field">
                  Dal
                  <input
                    name="startsOn"
                    type="date"
                    required
                    [(ngModel)]="d.body.startsOn"
                    (ngModelChange)="proposeMinimum(d.body)"
                  />
                </label>
                <label class="field">
                  Al (vuoto se a tempo indeterminato)
                  <input name="endsOn" type="date" [(ngModel)]="d.body.endsOn" />
                </label>
                @if (external()) {
                  <label class="field">
                    Tariffa a giornata (€)
                    <input
                      name="dailyRate"
                      type="number"
                      min="0.01"
                      step="0.01"
                      required
                      [(ngModel)]="d.body.dailyRate"
                    />
                  </label>
                } @else {
                  <label class="field">
                    Contratto nazionale
                    <select
                      name="agreementId"
                      required
                      [(ngModel)]="d.body.agreementId"
                      (ngModelChange)="d.body.level = undefined"
                    >
                      @for (a of agreements(); track a.id) {
                        <option [ngValue]="a.id">{{ a.name }}</option>
                      }
                    </select>
                  </label>
                  <label class="field">
                    Livello
                    <select
                      name="level"
                      required
                      [(ngModel)]="d.body.level"
                      (ngModelChange)="proposeMinimum(d.body)"
                    >
                      @for (l of levels(d.body.agreementId); track l) {
                        <option [ngValue]="l">{{ l }}</option>
                      }
                    </select>
                  </label>
                  <label class="field">
                    Paga base mensile (€)
                    <input
                      name="basePay"
                      type="number"
                      min="0.01"
                      step="0.01"
                      required
                      [(ngModel)]="d.body.basePay"
                    />
                  </label>
                  <label class="field">
                    Scatti di anzianità (€)
                    <input
                      name="seniorityPay"
                      type="number"
                      min="0"
                      step="0.01"
                      [(ngModel)]="d.body.seniorityPay"
                    />
                  </label>
                  <label class="field">
                    Anzianità dal (vuoto: dal primo contratto)
                    <input name="seniorityFrom" type="date" [(ngModel)]="d.body.seniorityFrom" />
                  </label>
                  <label class="field">
                    Superminimo (€)
                    <input
                      name="superminimum"
                      type="number"
                      min="0"
                      step="0.01"
                      [(ngModel)]="d.body.superminimum"
                    />
                  </label>
                  <label class="field">
                    Orario (% del tempo pieno)
                    <input
                      name="partTimePercent"
                      type="number"
                      min="1"
                      max="100"
                      step="0.01"
                      required
                      [(ngModel)]="d.body.partTimePercent"
                    />
                  </label>
                }
              </div>
              @if (!external()) {
                <p class="muted note">
                  Gli importi sono lordi e a tempo pieno: il part-time si calcola da solo.
                </p>
              }
              <div class="row">
                <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
                  Salva
                </button>
                <button class="btn btn--ghost" type="button" (click)="draft.set(null)">
                  Annulla
                </button>
              </div>
            </form>
          } @else if (external() || agreements().length) {
            <div class="row">
              <button class="btn btn--primary" type="button" (click)="create()">
                {{ s.contracts.length ? 'Cambia le condizioni' : 'Aggiungi il contratto' }}
              </button>
            </div>
          } @else {
            <app-alert tone="info">
              Prima aggiungi un contratto nazionale nella scheda Contratti nazionali.
            </app-alert>
          }
        }
      </div>
    </app-modal>
  `,
  styles: `
    .cost {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(10rem, 1fr));
      gap: 1rem;
      margin: 0;
    }
    dt {
      color: var(--color-muted);
      font-size: 0.85rem;
    }
    dd {
      margin: 0;
      font-weight: 600;
      font-size: 1.1rem;
    }
    .note {
      margin: 0;
    }
    td small {
      display: block;
    }
    .actions {
      text-align: right;
      white-space: nowrap;
    }
  `,
})
export class PaySheet implements OnInit {
  private readonly api = inject(PersonaleStipendiService);
  private readonly agreementsApi = inject(PersonaleContrattiNazionaliService);

  readonly employee = input.required<EmployeeResponse>();
  /** Contratti cambiati: chi mostra gli avvisi sui minimi li ricarica. */
  readonly changed = output<void>();
  readonly closed = output<void>();

  protected readonly money = formatMoney;
  protected readonly date = formatDate;
  protected readonly sheet = signal<PaySheetResponse | null>(null);
  protected readonly agreements = signal<AgreementResponse[]>([]);
  /** Contratto nel modulo; `id` nullo per uno nuovo. */
  protected readonly draft = signal<{ id: string | null; body: ContractRequest } | null>(null);
  protected readonly deleting = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    forkJoin([
      this.api.paySheet({ employeeId: this.employee().id }),
      this.agreementsApi.agreementList(),
    ]).subscribe({
      next: ([sheet, agreements]) => {
        this.agreements.set(agreements);
        this.sheet.set(sheet);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected external(): boolean {
    return this.employee().kind === 'EXTERNAL';
  }

  protected levels(agreementId?: string): string[] {
    const agreement = this.agreements().find((a) => a.id === agreementId);
    return agreement ? levelsOf(agreement) : [];
  }

  /** Scelto il livello, la paga base parte dal minimo di quel giorno e resta modificabile. */
  protected proposeMinimum(body: ContractRequest): void {
    const agreement = this.agreements().find((a) => a.id === body.agreementId);
    if (agreement && body.level && body.startsOn) {
      body.basePay = minimumOn(agreement, body.level, body.startsOn)?.amount ?? body.basePay;
    }
  }

  /** Il contratto nuovo parte dalle condizioni dell'ultimo. */
  protected create(): void {
    const last = this.sheet()?.contracts.at(0);
    this.draft.set({
      id: null,
      body: last
        ? { ...toRequest(last), startsOn: isoDay(new Date()), endsOn: undefined }
        : {
            startsOn: isoDay(new Date()),
            agreementId: this.external() ? undefined : this.agreements().at(0)?.id,
            partTimePercent: 100,
          },
    });
  }

  protected edit(contract: ContractResponse): void {
    this.draft.set({ id: contract.id, body: toRequest(contract) });
  }

  protected save(contractId: string | null): void {
    const draft = this.draft();
    if (!draft) {
      return;
    }
    const employeeId = this.employee().id;
    // I campi numerici e le date svuotati valgono null o '': alle API non si mandano.
    const body = Object.fromEntries(
      Object.entries(draft.body).filter(([, value]) => value !== null && value !== ''),
    ) as unknown as ContractRequest;
    this.apply(
      contractId
        ? this.api.payUpdateContract({ employeeId, contractId, body })
        : this.api.payAddContract({ employeeId, body }),
    );
  }

  protected remove(contract: ContractResponse): void {
    this.apply(
      this.api.payDeleteContract({ employeeId: this.employee().id, contractId: contract.id }),
    );
  }

  private apply(request: Observable<PaySheetResponse>): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (sheet) => {
        this.busy.set(false);
        this.draft.set(null);
        this.deleting.set(null);
        this.sheet.set(sheet);
        this.changed.emit();
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}

function toRequest(c: ContractResponse): ContractRequest {
  return {
    startsOn: c.startsOn,
    endsOn: c.endsOn ?? undefined,
    agreementId: c.agreementId ?? undefined,
    level: c.level ?? undefined,
    partTimePercent: c.partTimePercent,
    // Per un esterno gli importi mensili sono zero e non si mandano.
    basePay: c.basePay || undefined,
    seniorityPay: c.seniorityPay,
    superminimum: c.superminimum,
    dailyRate: c.dailyRate ?? undefined,
    seniorityFrom: c.seniorityFrom ?? undefined,
  };
}
