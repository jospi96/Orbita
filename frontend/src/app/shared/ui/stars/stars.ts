import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/** Voto da 1 a 5 in stelle; le mezze stelle si arrotondano. */
@Component({
  selector: 'app-stars',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { role: 'img', '[attr.aria-label]': 'label()' },
  template: `<span class="full">{{ full() }}</span
    ><span class="empty">{{ empty() }}</span>`,
  styles: `
    :host {
      display: inline-block;
      letter-spacing: 0.05em;
      white-space: nowrap;
    }
    .full {
      color: #b7791f;
    }
    .empty {
      color: color-mix(in srgb, var(--color-text) 25%, transparent);
    }
  `,
})
export class Stars {
  readonly rating = input.required<number>();
  /** Seguito del numero nel testo per chi non vede le stelle, nella lingua della pagina. */
  readonly outOf = input('stelle su 5');

  private readonly rounded = computed(() => Math.min(5, Math.max(0, Math.round(this.rating()))));
  protected readonly full = computed(() => '★'.repeat(this.rounded()));
  protected readonly empty = computed(() => '★'.repeat(5 - this.rounded()));
  protected readonly label = computed(
    () => `${this.rating().toLocaleString('it')} ${this.outOf()}`,
  );
}
