import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { MenuSection } from './sections/menu-section';
import { StorefrontsSection } from './sections/storefronts-section';
import { TestimonialsSection } from './sections/testimonials-section';

type Tab = 'insegne' | 'menu' | 'opinioni';

/** Back office del negozio online: insegne e domini, menu, "Dicono di noi". */
@Component({
  selector: 'app-storefront-page',
  imports: [StorefrontsSection, MenuSection, TestimonialsSection],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <div class="page-header">
        <h1>Negozio online</h1>
        <a class="btn btn--ghost" href="/shop" target="_blank" rel="noopener">Apri il negozio</a>
      </div>
      <div class="tabs" role="tablist">
        @for (t of tabs; track t.id) {
          <button
            type="button"
            role="tab"
            [attr.aria-selected]="tab() === t.id"
            (click)="tab.set(t.id)"
          >
            {{ t.label }}
          </button>
        }
      </div>
      @switch (tab()) {
        @case ('insegne') {
          <app-storefronts-section />
        }
        @case ('menu') {
          <app-menu-section />
        }
        @case ('opinioni') {
          <app-testimonials-section />
        }
      }
    </section>
  `,
})
export class StorefrontPage {
  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'insegne', label: 'Insegne e footer' },
    { id: 'menu', label: 'Menu' },
    { id: 'opinioni', label: 'Dicono di noi' },
  ];
  protected readonly tab = signal<Tab>('insegne');
}
