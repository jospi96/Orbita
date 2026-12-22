import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export interface BarItem {
  label: string;
  value: number;
  /** Si legge passando il mouse. */
  detail?: string;
}

/** Classifica a barre orizzontali; con una voce sola la barra non direbbe niente e resta il numero. */
@Component({
  selector: 'app-bar-list',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ul>
      @for (item of items(); track item.label) {
        <li [attr.title]="item.detail ?? null">
          <span class="name">{{ item.label }}</span>
          <span class="value">{{ format()(item.value) }}</span>
          @if (items().length > 1) {
            <span class="track" aria-hidden="true">
              <span class="bar" [style.width.%]="width(item.value)"></span>
            </span>
          }
        </li>
      } @empty {
        <li class="muted">Nessun dato nel periodo.</li>
      }
    </ul>
  `,
  styles: `
    ul {
      list-style: none;
      margin: 0.5rem 0 0;
      padding: 0;
      display: grid;
      gap: 0.25rem;
    }
    li {
      display: grid;
      grid-template-columns: minmax(0, 1fr) auto;
      gap: 0.25rem 1rem;
      padding: 0.35rem 0.5rem;
      margin: 0 -0.5rem;
      border-radius: var(--radius);
    }
    li:hover {
      background: var(--color-hover);
    }
    .name {
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    .value {
      font-variant-numeric: tabular-nums;
    }
    .track {
      grid-column: 1 / -1;
      height: 8px;
    }
    .bar {
      display: block;
      height: 100%;
      min-width: 2px;
      background: var(--color-primary);
      border-radius: 0 4px 4px 0;
    }
  `,
})
export class BarList {
  readonly items = input.required<BarItem[]>();
  readonly format = input<(value: number) => string>(String);

  private readonly max = computed(() => Math.max(0, ...this.items().map((i) => i.value)));

  protected width(value: number): number {
    return this.max() > 0 ? Math.max(0, (value / this.max()) * 100) : 0;
  }
}
