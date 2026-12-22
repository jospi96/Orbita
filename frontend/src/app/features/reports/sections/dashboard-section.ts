import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  output,
  signal,
} from '@angular/core';
import { DashboardResponse, SalesSlice } from '@core/api/generated/models';
import { ReportService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { BarItem, BarList } from '@shared/components/charts/bar-list';
import { ColumnChart, ColumnPoint } from '@shared/components/charts/column-chart';
import { Alert } from '@shared/ui/alert/alert';
import { formatMoney } from '@shared/util/format';
import { Period, PeriodFilter, presetPeriod } from './period-filter';
import { ReportType } from './report-options';

interface Tile {
  label: string;
  value: string;
  /** Variazione rispetto al periodo prima, in percentuale; nulla se prima non c'era niente. */
  change: number | null;
  before: string;
}

const COMPACT = new Intl.NumberFormat('it', { notation: 'compact', maximumFractionDigits: 1 });
const WHOLE = new Intl.NumberFormat('it');
const PERCENT = new Intl.NumberFormat('it', {
  maximumFractionDigits: 1,
  signDisplay: 'exceptZero',
});

const euro = (value: number) => formatMoney(value, 'EUR');

/** Statistiche del periodo: totali confrontati con il periodo prima, andamento e classifiche. */
@Component({
  selector: 'app-dashboard-section',
  imports: [Alert, BarList, ColumnChart, PeriodFilter],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="row filters"><app-period-filter [(period)]="period" /></div>
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (data(); as d) {
      <div class="stack" [class.loading]="loading()" [attr.aria-busy]="loading()">
        <div class="tiles">
          @for (t of tiles(); track t.label) {
            <div class="card tile">
              <span class="muted">{{ t.label }}</span>
              <strong>{{ t.value }}</strong>
              <span class="muted change">
                @if (t.change !== null) {
                  <b [class.up]="t.change > 0" [class.down]="t.change < 0">
                    {{ percent(t.change) }}%
                  </b>
                }
                prima: {{ t.before }}
              </span>
            </div>
          }
        </div>

        <section class="card">
          <header>
            <h2>Vendite {{ granularity() }}</h2>
            <button
              class="btn btn--ghost btn--small"
              type="button"
              (click)="open('SALES_BY_PERIOD')"
            >
              Apri la tabella
            </button>
          </header>
          <p class="muted">Incassato con IVA e spedizione, tolti sconti e rimborsi.</p>
          @if (d.current.orders) {
            <app-column-chart
              label="Vendite del periodo"
              [points]="points()"
              [format]="euro"
              [tick]="compact"
            />
          } @else {
            <p>Nessun ordine pagato nel periodo.</p>
          }
        </section>

        <div class="charts">
          @for (c of rankings(); track c.type) {
            <section class="card">
              <header>
                <h2>{{ c.title }}</h2>
                <button class="btn btn--ghost btn--small" type="button" (click)="open(c.type)">
                  Apri la tabella
                </button>
              </header>
              <app-bar-list [items]="c.items" [format]="euro" />
            </section>
          }
        </div>

        <section class="card">
          <h2>Magazzino oggi</h2>
          <div class="stock">
            @for (s of stock(); track s.type) {
              <button type="button" (click)="open(s.type)">
                <span class="muted">{{ s.label }}</span>
                <strong>{{ s.value }}</strong>
                @if (s.detail) {
                  <span class="muted">{{ s.detail }}</span>
                }
              </button>
            }
          </div>
        </section>
      </div>
    }
  `,
  styles: `
    .filters {
      margin-bottom: 1rem;
      align-items: end;
    }
    .loading {
      opacity: 0.55;
    }
    .tiles,
    .stock {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
      gap: 1rem;
    }
    .tile {
      display: grid;
      gap: 0.15rem;
    }
    .tile strong,
    .stock strong {
      font-size: 1.5rem;
      font-weight: 600;
      line-height: 1.25;
    }
    .change {
      font-size: 0.8125rem;
    }
    .change b {
      font-weight: 600;
      margin-right: 0.35rem;
      color: var(--color-text);
    }
    .change .up {
      color: var(--color-success);
    }
    .change .down {
      color: var(--color-danger);
    }
    header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 1rem;
    }
    header h2,
    p {
      margin: 0;
    }
    .charts {
      columns: 2 24rem;
      column-gap: 1rem;
    }
    .charts .card {
      break-inside: avoid;
    }
    .charts .card:not(:last-child) {
      margin-bottom: 1rem;
    }
    .stock button {
      display: grid;
      align-content: start;
      gap: 0.15rem;
      padding: 0.75rem;
      text-align: left;
      font: inherit;
      color: inherit;
      background: none;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
      cursor: pointer;
    }
    .stock button:hover {
      background: var(--color-hover);
    }
  `,
})
export class DashboardSection {
  private readonly api = inject(ReportService);

  /** L'utente vuole la tabella dietro a un grafico, per lo stesso periodo. */
  readonly opened = output<{ type: ReportType; period: Period }>();

  protected readonly period = signal<Period>(presetPeriod('30'));
  protected readonly data = signal<DashboardResponse | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly euro = euro;
  protected readonly compact = (value: number) => COMPACT.format(value);

  protected readonly granularity = computed(
    () =>
      ({ DAY: 'giorno per giorno', WEEK: 'per settimana', MONTH: 'per mese' })[
        this.data()!.granularity
      ],
  );

  protected readonly tiles = computed<Tile[]>(() => {
    const { current, previous } = this.data()!;
    const tile = (label: string, now: number, before: number, format: (v: number) => string) => ({
      label,
      value: format(now),
      change: before > 0 ? ((now - before) / before) * 100 : null,
      before: format(before),
    });
    const whole = (v: number) => WHOLE.format(v);
    const share = current.marginPercent;
    return [
      tile('Vendite', current.sales, previous.sales, euro),
      tile('Ordini', current.orders, previous.orders, whole),
      tile('Valore medio di un ordine', current.averageOrder, previous.averageOrder, euro),
      tile(
        share == null ? 'Margine' : `Margine (${WHOLE.format(share)}% dei ricavi)`,
        current.margin,
        previous.margin,
        euro,
      ),
    ];
  });

  protected readonly points = computed<ColumnPoint[]>(() => {
    const { series, granularity } = this.data()!;
    const short = new Intl.DateTimeFormat(
      'it',
      granularity === 'MONTH'
        ? { month: 'short', year: '2-digit' }
        : { day: 'numeric', month: 'short' },
    );
    return series.map((p) => ({
      label: p.label,
      short: short.format(new Date(`${p.start}T00:00:00`)),
      value: p.sales,
      detail: p.orders === 1 ? '1 ordine' : `${p.orders} ordini`,
    }));
  });

  protected readonly rankings = computed(() => {
    const d = this.data()!;
    const all: { type: ReportType; title: string; items: BarItem[] }[] = [
      { type: 'SALES_BY_PRODUCT', title: 'Prodotti più venduti', items: this.bars(d.products) },
      { type: 'SALES_BY_CATEGORY', title: 'Categorie', items: this.bars(d.categories) },
      { type: 'SALES_BY_BRAND', title: 'Marchi', items: this.bars(d.brands) },
      { type: 'SALES_BY_CHANNEL', title: 'Canali', items: this.bars(d.channels) },
      { type: 'SALES_BY_COUNTRY', title: 'Paesi', items: this.bars(d.countries) },
    ];
    return all;
  });

  protected readonly stock = computed(() => {
    const s = this.data()!.stock;
    const tiles: { type: ReportType; label: string; value: string; detail?: string }[] = [
      { type: 'STOCK_VALUE', label: 'Valore al costo medio', value: euro(s.value) },
      { type: 'LOW_STOCK', label: 'Sotto scorta', value: WHOLE.format(s.lowStock) },
      {
        type: 'STALE_PRODUCTS',
        label: 'Fermi da 90 giorni',
        value: WHOLE.format(s.staleProducts),
        detail: `valgono ${euro(s.staleValue)}`,
      },
      {
        type: 'EXPIRING_LOTS',
        label: 'Lotti in scadenza',
        value: WHOLE.format(s.expiringLots),
        detail: 'entro 30 giorni',
      },
    ];
    return tiles;
  });

  constructor() {
    effect((onCleanup) => {
      const request = this.api.reportDashboard(this.period()).subscribe({
        next: (data) => {
          this.data.set(data);
          this.error.set(null);
          this.loading.set(false);
        },
        error: (e: unknown) => {
          this.error.set(problemMessage(e));
          this.loading.set(false);
        },
      });
      this.loading.set(!request.closed);
      onCleanup(() => request.unsubscribe());
    });
  }

  protected open(type: ReportType): void {
    this.opened.emit({ type, period: this.period() });
  }

  protected percent(value: number): string {
    return PERCENT.format(value);
  }

  private bars(slices: SalesSlice[]): BarItem[] {
    return slices.map((s) => ({
      label: s.label,
      value: s.sales,
      detail: s.pieces === 1 ? '1 pezzo' : `${s.pieces} pezzi`,
    }));
  }
}
