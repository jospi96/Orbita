import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { AgreementRulesSection } from './sections/agreement-rules-section';
import { CompanySection } from './sections/company-section';
import { LocalTaxesSection } from './sections/local-taxes-section';
import { PayItemsSection } from './sections/pay-items-section';
import { PensionSection } from './sections/pension-section';
import { SlipsSection } from './sections/slips-section';
import { TaxRulesSection } from './sections/tax-rules-section';

type Tab = 'cedolini' | 'voci' | 'regole' | 'contratti' | 'addizionali' | 'fondi' | 'azienda';

/** Cedolini del mese e regole con cui si calcolano. */
@Component({
  selector: 'app-payroll-page',
  imports: [
    SlipsSection,
    PayItemsSection,
    TaxRulesSection,
    AgreementRulesSection,
    LocalTaxesSection,
    PensionSection,
    CompanySection,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <div class="page-header">
        <h1>Cedolini</h1>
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
        @case ('cedolini') {
          <app-slips-section />
        }
        @case ('voci') {
          <app-pay-items-section />
        }
        @case ('regole') {
          <app-tax-rules-section />
        }
        @case ('contratti') {
          <app-agreement-rules-section />
        }
        @case ('addizionali') {
          <app-local-taxes-section />
        }
        @case ('fondi') {
          <app-pension-section />
        }
        @case ('azienda') {
          <app-company-section />
        }
      }
    </section>
  `,
})
export class PayrollPage {
  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    { id: 'cedolini', label: 'Cedolini del mese' },
    { id: 'voci', label: 'Voci di paga' },
    { id: 'regole', label: 'Imposte e contributi' },
    { id: 'contratti', label: 'Regole dei contratti' },
    { id: 'addizionali', label: 'Addizionali' },
    { id: 'fondi', label: 'Fondi pensione' },
    { id: 'azienda', label: 'Azienda e avvio' },
  ];
  protected readonly tab = signal<Tab>('cedolini');
}
