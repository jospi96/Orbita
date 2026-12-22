import { EcommerceNav } from '@shared/components/ecommerce-nav/ecommerce-nav';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { Permission } from '@core/auth/auth.models';
import { AttributesSection } from './sections/attributes-section';
import { BrandsSection } from './sections/brands-section';
import { CategoriesSection } from './sections/categories-section';
import { ExtensionsSection } from '@shared/components/extensions-section/extensions-section';
import { ImportSection } from './sections/import-section';
import { LanguagesSection } from './sections/languages-section';
import { ProductsSection } from './sections/products-section';

type Tab = 'prodotti' | 'marchi' | 'attributi' | 'categorie' | 'import' | 'lingue' | 'estensioni';

/** Back office del catalogo: prodotti, anagrafiche, import CSV, lingue ed estensioni. */
@Component({
  selector: 'app-catalog-page',
  imports: [
    EcommerceNav,
    ProductsSection,
    BrandsSection,
    AttributesSection,
    CategoriesSection,
    ImportSection,
    LanguagesSection,
    ExtensionsSection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <app-ecommerce-nav />
      <div class="page-header">
        <h1>Catalogo</h1>
      </div>
      <div class="tabs" role="tablist">
        @for (t of tabs(); track t.id) {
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
        @case ('prodotti') {
          <app-products-section />
        }
        @case ('marchi') {
          <app-brands-section />
        }
        @case ('attributi') {
          <app-attributes-section />
        }
        @case ('categorie') {
          <app-categories-section />
        }
        @case ('import') {
          <app-import-section />
        }
        @case ('lingue') {
          <app-languages-section />
        }
        @case ('estensioni') {
          <app-extensions-section />
        }
      }
    </section>
  `,
})
export class CatalogPage {
  private readonly session = inject(AuthSession);
  private readonly allTabs: readonly { id: Tab; label: string; permission: Permission }[] = [
    { id: 'prodotti', label: 'Prodotti', permission: 'PRODUCTS_MANAGE' },
    { id: 'marchi', label: 'Marchi', permission: 'PRODUCTS_MANAGE' },
    { id: 'attributi', label: 'Attributi', permission: 'PRODUCTS_MANAGE' },
    { id: 'categorie', label: 'Categorie', permission: 'PRODUCTS_MANAGE' },
    { id: 'import', label: 'Import CSV', permission: 'PRODUCTS_MANAGE' },
    { id: 'lingue', label: 'Lingue', permission: 'PRODUCTS_MANAGE' },
    { id: 'estensioni', label: 'Estensioni', permission: 'EXTENSIONS_MANAGE' },
  ];

  protected readonly tabs = computed(() =>
    this.allTabs.filter((t) => this.session.can(t.permission)),
  );
  protected readonly tab = signal<Tab>(this.tabs()[0]?.id ?? 'prodotti');
}
