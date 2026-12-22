import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { niceTicks } from './nice-scale';

/** Una colonna del grafico; `detail` si legge solo nel riquadro. */
export interface ColumnPoint {
  label: string;
  /** Etichetta corta per l'asse. */
  short: string;
  value: number;
  detail?: string;
}

/** Oltre queste etichette l'asse orizzontale non si legge. */
const MAX_LABELS = 6;

/** Colonne nel tempo, una sola serie: il valore esatto si legge passando il mouse o con il tab. */
@Component({
  selector: 'app-column-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="plot" role="list" [attr.aria-label]="label()" (mouseleave)="active.set(null)">
      <div class="grid" aria-hidden="true">
        @for (t of ticks(); track t) {
          <div class="tick" [style.bottom.%]="percent(t)">
            <span>{{ tick()(t) }}</span>
          </div>
        }
      </div>
      <div class="columns">
        @for (p of points(); track $index) {
          <div
            class="slot"
            role="listitem"
            tabindex="0"
            [class.slot--active]="active() === $index"
            [attr.aria-label]="
              p.label + ': ' + format()(p.value) + (p.detail ? ', ' + p.detail : '')
            "
            (mouseenter)="active.set($index)"
            (focus)="active.set($index)"
            (blur)="active.set(null)"
          >
            <div class="column" [style.height.%]="percent(p.value)"></div>
          </div>
        }
      </div>
      @if (tooltip(); as t) {
        <div
          class="tooltip"
          aria-hidden="true"
          [class.tooltip--end]="t.position > 60"
          [style.left.%]="t.position > 60 ? null : t.position"
          [style.right.%]="t.position > 60 ? 100 - t.position : null"
        >
          <strong>{{ format()(t.point.value) }}</strong>
          @if (t.point.detail) {
            <span>{{ t.point.detail }}</span>
          }
          <span>{{ t.point.label }}</span>
        </div>
      }
    </div>
    <div class="axis" aria-hidden="true">
      @for (p of points(); track $index) {
        <span>
          @if ($index % every() === 0) {
            <i>{{ p.short }}</i>
          }
        </span>
      }
    </div>
  `,
  styles: `
    :host {
      display: block;
      --axis: 3.25rem;
    }
    .plot {
      position: relative;
      height: 15rem;
      margin: 0.75rem 0 0 var(--axis);
    }
    .tick {
      position: absolute;
      left: 0;
      right: 0;
      border-top: 1px solid var(--color-border);
    }
    .tick span {
      position: absolute;
      right: 100%;
      top: 0;
      transform: translateY(-50%);
      padding-right: 0.5rem;
      white-space: nowrap;
      font-variant-numeric: tabular-nums;
    }
    .tick span,
    .axis {
      font-size: 0.75rem;
      color: var(--color-muted);
    }
    .columns {
      position: absolute;
      inset: 0;
      display: flex;
    }
    .slot {
      flex: 1 1 0;
      min-width: 0;
      display: flex;
      align-items: flex-end;
      justify-content: center;
      padding: 0 1px;
      outline-offset: -2px;
    }
    .slot--active {
      background: var(--color-hover);
    }
    .column {
      width: 70%;
      max-width: 24px;
      background: var(--color-primary);
      border-radius: 4px 4px 0 0;
    }
    .slot--active .column {
      background: color-mix(in srgb, var(--color-primary) 82%, var(--color-surface));
    }
    .axis {
      display: flex;
      margin: 0.35rem 0 0 var(--axis);
      height: 1.2rem;
    }
    .axis span {
      flex: 1 1 0;
      min-width: 0;
      display: flex;
      justify-content: center;
    }
    .axis i {
      font-style: normal;
      white-space: nowrap;
    }
    .tooltip {
      position: absolute;
      top: 0;
      display: grid;
      gap: 0.1rem;
      margin-left: 0.75rem;
      padding: 0.5rem 0.75rem;
      background: var(--color-surface);
      border: 1px solid var(--color-border-strong);
      border-radius: var(--radius);
      box-shadow: 0 4px 12px color-mix(in srgb, var(--color-text) 12%, transparent);
      font-size: 0.8125rem;
      white-space: nowrap;
      pointer-events: none;
      z-index: 1;
    }
    .tooltip--end {
      margin: 0 0.75rem 0 0;
    }
    .tooltip strong {
      font-size: 0.9375rem;
    }
    .tooltip span {
      color: var(--color-muted);
    }
  `,
})
export class ColumnChart {
  readonly points = input.required<ColumnPoint[]>();
  /** Che cosa mostra il grafico, per chi usa un lettore di schermo. */
  readonly label = input.required<string>();
  readonly format = input<(value: number) => string>(String);
  /** Formato breve per l'asse. */
  readonly tick = input<(value: number) => string>(String);

  protected readonly active = signal<number | null>(null);
  protected readonly ticks = computed(() =>
    niceTicks(Math.max(0, ...this.points().map((p) => p.value))),
  );
  protected readonly every = computed(() => Math.ceil(this.points().length / MAX_LABELS));
  protected readonly tooltip = computed(() => {
    const index = this.active();
    const point = index === null ? undefined : this.points()[index];
    return point ? { point, position: ((index! + 0.5) / this.points().length) * 100 } : null;
  });

  protected percent(value: number): number {
    const ticks = this.ticks();
    return Math.max(0, (value / ticks[ticks.length - 1]) * 100);
  }
}
