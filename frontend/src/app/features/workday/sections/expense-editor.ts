import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  linkedSignal,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExpenseReportResponse, ExpenseSettingsDto, WorkTarget } from '@core/api/generated/models';
import { PersonaleLeMieNoteSpeseService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import {
  EXPENSE_KINDS,
  TRIP_AREAS,
  TripArea,
  needsTraceablePayment,
} from '@shared/util/expense-labels';
import { formatMoney, isoDay } from '@shared/util/format';
import { concatMap, from, last, of, switchMap, tap } from 'rxjs';
import {
  ItemDraft,
  ReportDraft,
  dailyAllowance,
  draftTotal,
  newItem,
  toDraft,
  toRequest,
  tripDays,
  withPeriod,
} from './expense-draft';

/** Scrive o corregge una nota spese; le ricevute si caricano al salvataggio. */
@Component({
  selector: 'app-expense-editor',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let d = draft();
    <form class="stack" #f="ngForm">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (report()?.reason; as reason) {
        <app-alert tone="info">Da correggere: {{ reason }}</app-alert>
      }
      <div class="grid-2">
        <label class="field">
          Titolo
          <input
            name="title"
            required
            maxlength="200"
            placeholder="Per esempio: riunione a Milano"
            [ngModel]="d.title"
            (ngModelChange)="patch({ title: $event })"
          />
        </label>
        <label class="field">
          Commessa
          <select
            name="target"
            [ngModel]="d.targetId"
            (ngModelChange)="patch({ targetId: $event })"
          >
            <option value="">Nessuna</option>
            @for (t of choices(); track t.id) {
              <option [value]="t.id">{{ t.label }}</option>
            }
          </select>
        </label>
        <label class="field">
          Dal
          <input
            name="startsOn"
            type="date"
            required
            [ngModel]="d.startsOn"
            (ngModelChange)="move({ startsOn: $event })"
          />
        </label>
        <label class="field">
          Al, compreso
          <input
            name="endsOn"
            type="date"
            required
            [min]="d.startsOn"
            [ngModel]="d.endsOn"
            (ngModelChange)="move({ endsOn: $event })"
          />
        </label>
        <label class="field">
          Trasferta
          <select name="area" [ngModel]="d.area" (ngModelChange)="chooseArea($event)">
            @for (a of areas; track a.code) {
              <option [value]="a.code">{{ a.label }}</option>
            }
          </select>
        </label>
        @if (d.area !== 'NONE') {
          <label class="field">
            Destinazione
            <input
              name="destination"
              maxlength="200"
              [ngModel]="d.destination"
              (ngModelChange)="patch({ destination: $event })"
            />
          </label>
        }
        @if (daily()) {
          <label class="field">
            Giorni di indennità
            <input
              name="allowanceDays"
              type="number"
              min="0"
              step="0.5"
              required
              [max]="days()"
              [ngModel]="d.allowanceDays"
              (ngModelChange)="patch({ allowanceDays: $event })"
            />
            <small>{{ money(daily()) }} al giorno, al massimo {{ days() }}.</small>
          </label>
        }
      </div>
      @for (x of d.items; track $index; let i = $index) {
        <fieldset class="item">
          <legend>Spesa {{ i + 1 }}</legend>
          <div class="grid">
            <label class="field">
              Tipo
              <select
                [name]="'kind' + i"
                [ngModel]="x.kind"
                (ngModelChange)="patchItem(i, { kind: $event })"
              >
                @for (k of kinds(); track k.code) {
                  <option [value]="k.code">{{ k.label }}</option>
                }
              </select>
            </label>
            <label class="field">
              Descrizione
              <input
                required
                maxlength="300"
                [name]="'description' + i"
                [ngModel]="x.description"
                (ngModelChange)="patchItem(i, { description: $event })"
              />
            </label>
            <label class="field">
              Giorno
              <input
                type="date"
                required
                [name]="'day' + i"
                [min]="d.startsOn"
                [max]="d.endsOn"
                [ngModel]="x.day"
                (ngModelChange)="patchItem(i, { day: $event })"
              />
            </label>
            @if (x.kind === 'CAR') {
              <label class="field">
                Chilometri
                <input
                  type="number"
                  min="0.1"
                  step="0.1"
                  required
                  [name]="'km' + i"
                  [ngModel]="x.km"
                  (ngModelChange)="patchItem(i, { km: $event })"
                />
                <small>{{ money(settings().mileageRate ?? 0, 'EUR', 4) }} al chilometro.</small>
              </label>
            } @else {
              <label class="field">
                Importo (€)
                <input
                  type="number"
                  min="0.01"
                  step="0.01"
                  required
                  [name]="'amount' + i"
                  [ngModel]="x.amount"
                  (ngModelChange)="patchItem(i, { amount: $event })"
                />
              </label>
              <label class="field">
                Ricevuta
                <input
                  type="file"
                  accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
                  (change)="pick(i, $event)"
                />
                <small>{{ receipt(x) }}</small>
              </label>
            }
          </div>
          <div class="row">
            @if (traceable(x)) {
              <label class="check">
                <input
                  type="checkbox"
                  [name]="'traceable' + i"
                  [ngModel]="x.traceable"
                  (ngModelChange)="patchItem(i, { traceable: $event })"
                />
                Pagata con carta o bonifico
              </label>
            }
            @if (d.targetId) {
              <label class="check">
                <input
                  type="checkbox"
                  [name]="'rebillable' + i"
                  [ngModel]="x.rebillable"
                  (ngModelChange)="patchItem(i, { rebillable: $event })"
                />
                Da riaddebitare al cliente
              </label>
            }
            <button class="btn btn--ghost btn--small" type="button" (click)="remove(i)">
              Togli
            </button>
          </div>
          @if (traceable(x) && !x.traceable) {
            <p class="muted">In contanti il rimborso è tassato come stipendio.</p>
          }
        </fieldset>
      }
      <div class="row foot">
        <button class="btn" type="button" (click)="add()">Aggiungi una spesa</button>
        <span
          >Totale <strong>{{ money(total()) }}</strong></span
        >
      </div>
      <div class="row">
        <button
          class="btn btn--primary"
          type="button"
          [disabled]="busy() || f.invalid || !total()"
          (click)="save(true)"
        >
          Salva e manda al responsabile
        </button>
        <button class="btn" type="button" [disabled]="busy() || f.invalid" (click)="save(false)">
          Salva senza mandare
        </button>
      </div>
    </form>
  `,
  styles: `
    .item {
      margin: 0;
      padding: 0.75rem 1rem 1rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
    }
    .item p {
      margin: 0.5rem 0 0;
    }
    legend {
      padding: 0 0.35rem;
      font-weight: 600;
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr));
      gap: 0.75rem;
      margin-bottom: 0.75rem;
    }
    .foot {
      justify-content: space-between;
    }
  `,
})
export class ExpenseEditor {
  private readonly api = inject(PersonaleLeMieNoteSpeseService);

  readonly report = input.required<ExpenseReportResponse | null>();
  readonly targets = input.required<readonly WorkTarget[]>();
  readonly settings = input.required<ExpenseSettingsDto>();
  readonly saved = output<ExpenseReportResponse>();

  protected readonly areas = TRIP_AREAS;
  protected readonly money = formatMoney;
  protected readonly draft = linkedSignal<ReportDraft>(() =>
    toDraft(this.report(), isoDay(new Date())),
  );
  /** Id della nota appena creata: se una ricevuta non passa, il secondo tentativo la aggiorna. */
  private readonly savedId = linkedSignal(() => this.report()?.id ?? null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly days = computed(() => tripDays(this.draft()));
  protected readonly daily = computed(() => dailyAllowance(this.draft().area, this.settings()));
  protected readonly total = computed(() => draftTotal(this.draft(), this.settings()));
  /** L'auto propria si puo' scegliere solo se l'azienda ha indicato quanto rimborsa. */
  protected readonly kinds = computed(() =>
    EXPENSE_KINDS.filter((k) => k.code !== 'CAR' || this.settings().mileageRate !== null),
  );
  /** Le commesse assegnate, piu' quella gia' scritta se nel frattempo e' stata chiusa. */
  protected readonly choices = computed(() => {
    const report = this.report();
    const targets = this.targets();
    return !report?.targetId || targets.some((t) => t.id === report.targetId)
      ? targets
      : [...targets, { id: report.targetId, label: report.targetLabel ?? '' }];
  });

  protected traceable(item: ItemDraft): boolean {
    return needsTraceablePayment(item.kind, this.draft().area);
  }

  protected receipt(item: ItemDraft): string {
    if (item.file) {
      return item.file.name;
    }
    return item.receiptName ?? 'PDF, JPEG o PNG, fino a 5 MB.';
  }

  protected patch(change: Partial<ReportDraft>): void {
    this.draft.update((d) => ({ ...d, ...change }));
  }

  protected patchItem(index: number, change: Partial<ItemDraft>): void {
    this.patch({
      items: this.draft().items.map((item, i) => (i === index ? { ...item, ...change } : item)),
    });
  }

  protected move(period: { startsOn?: string; endsOn?: string }): void {
    this.draft.update((d) => withPeriod(d, period));
  }

  /** Scegliendo la trasferta si propone l'indennita' per tutti i giorni. */
  protected chooseArea(area: TripArea): void {
    const paid = dailyAllowance(area, this.settings()) > 0;
    this.patch({ area, allowanceDays: paid ? this.days() : 0 });
  }

  protected add(): void {
    const d = this.draft();
    this.patch({ items: [...d.items, newItem(d.items.at(-1)?.day ?? d.startsOn)] });
  }

  protected remove(index: number): void {
    this.patch({ items: this.draft().items.filter((_, i) => i !== index) });
  }

  protected pick(index: number, event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0] ?? null;
    this.patchItem(index, { file });
  }

  protected save(send: boolean): void {
    this.busy.set(true);
    this.error.set(null);
    const body = toRequest(this.draft());
    const id = this.savedId();
    const files = this.draft().items.map((item) => item.file);
    (id ? this.api.myExpenseUpdate({ id, body }) : this.api.myExpenseCreate({ body }))
      .pipe(
        tap((report) => this.remember(report)),
        switchMap((report) => this.upload(report, files)),
        switchMap((report) => (send ? this.api.myExpenseSubmit({ id: report.id }) : of(report))),
      )
      .subscribe({
        next: (report) => {
          this.busy.set(false);
          this.saved.emit(report);
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }

  /** Le spese salvate hanno un id: salvando di nuovo non perdono la ricevuta. */
  private remember(report: ExpenseReportResponse): void {
    this.savedId.set(report.id);
    this.patch({
      items: this.draft().items.map((item, i) => ({ ...item, id: report.items[i]?.id })),
    });
  }

  private upload(report: ExpenseReportResponse, files: readonly (File | null)[]) {
    const uploads = files.flatMap((file, i) =>
      file && report.items[i].kind !== 'CAR' ? [{ file, itemId: report.items[i].id }] : [],
    );
    if (!uploads.length) {
      return of(report);
    }
    return from(uploads).pipe(
      concatMap(({ file, itemId }) =>
        this.api.myExpenseAttach({ id: report.id, itemId, body: { file } }),
      ),
      last(),
    );
  }
}
