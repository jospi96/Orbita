import { ChangeDetectionStrategy, Component, inject, input, output } from '@angular/core';
import { ControlContainer, FormsModule, NgForm } from '@angular/forms';
import { Address, countryName } from './buyer';
import { ShopText } from './shop-texts';
import { ShopState } from './shop.state';

/** Campi di un indirizzo dentro il form che li ospita. Senza un elenco di paesi si scrive il codice. */
@Component({
  selector: 'app-shop-address-fields',
  imports: [FormsModule],
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let a = address();
    <label class="field"
      >{{ shop.t(label()) }}
      <input [name]="prefix() + 'line'" autocomplete="address-line1" required [(ngModel)]="a.line"
    /></label>
    <div class="row">
      <label class="field"
        >{{ shop.t('CAP') }}
        <input
          [name]="prefix() + 'postalCode'"
          autocomplete="postal-code"
          required
          [pattern]="a.country === 'IT' ? '\\\\s*[0-9]{5}\\\\s*' : '.*'"
          [(ngModel)]="a.postalCode"
          #postalCode="ngModel"
        />
        @if (postalCode.hasError('pattern')) {
          <small class="hint">{{ shop.t('Cinque cifre, es. 20121') }}</small>
        }
      </label>
      <label class="field"
        >{{ shop.t('Città') }}
        <input
          [name]="prefix() + 'city'"
          autocomplete="address-level2"
          required
          [(ngModel)]="a.city"
      /></label>
      <label class="field"
        >{{ shop.t('Provincia') }}
        <input
          [name]="prefix() + 'province'"
          autocomplete="address-level1"
          [pattern]="a.country === 'IT' ? '\\\\s*[A-Za-z]{2}\\\\s*' : '.*'"
          [(ngModel)]="a.province"
          #province="ngModel"
        />
        @if (province.hasError('pattern')) {
          <small class="hint">{{ shop.t('Sigla di due lettere, es. MI') }}</small>
        }
      </label>
    </div>
    @if (countries().length) {
      <label class="field"
        >{{ shop.t('Paese') }}
        <select
          [name]="prefix() + 'country'"
          [ngModel]="a.country"
          (ngModelChange)="setCountry($event)"
        >
          @for (code of countries(); track code) {
            <option [value]="code">{{ name(code) }}</option>
          }
        </select>
      </label>
    } @else {
      <label class="field"
        >{{ shop.t('Paese (codice a due lettere, es. IT)') }}
        <input
          [name]="prefix() + 'country'"
          required
          minlength="2"
          maxlength="2"
          [ngModel]="a.country"
          (ngModelChange)="setCountry($event)"
      /></label>
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: 1rem;
    }
    .row {
      display: flex;
      gap: 0.8rem;
      flex-wrap: wrap;
    }
    .row:has(> .field) {
      align-items: start;
    }
    .row .field {
      flex: 1 1 10rem;
      align-content: start;
    }
    .hint {
      color: var(--color-danger);
    }
  `,
})
export class ShopAddressFields {
  protected readonly shop = inject(ShopState);

  readonly address = input.required<Address>();
  readonly prefix = input('');
  readonly label = input<ShopText>('Indirizzo');
  /** Paesi tra cui scegliere; vuoto se vanno bene tutti. */
  readonly countries = input<string[]>([]);
  readonly countryChanged = output<string>();

  protected name(code: string): string {
    return countryName(code, this.shop.language());
  }

  protected setCountry(value: string): void {
    const code = (value ?? '').toUpperCase();
    this.address().country = code;
    if (code.length === 2) {
      this.countryChanged.emit(code);
    }
  }
}
