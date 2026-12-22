import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { ControlContainer, FormsModule, NgForm } from '@angular/forms';
import { Address, InvoiceForm } from './buyer';
import { ShopAddressFields } from './shop-address-fields';

/** Dati per la fattura dentro il form che li ospita. */
@Component({
  selector: 'app-shop-invoice-fields',
  imports: [FormsModule, ShopAddressFields],
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let i = invoice();
    <label class="field"
      >Ragione sociale o nome e cognome <input name="billName" required [(ngModel)]="i.name"
    /></label>
    <div class="row">
      <label class="field">Codice fiscale <input name="taxCode" [(ngModel)]="i.taxCode" /></label>
      <label class="field"
        >Partita IVA <input name="vatId" [(ngModel)]="i.vatId" (change)="vatChanged.emit()"
      /></label>
    </div>
    <div class="row">
      <label class="field"
        >Codice destinatario SDI <input name="sdiCode" maxlength="7" [(ngModel)]="i.sdiCode"
      /></label>
      <label class="field">PEC <input name="pec" type="email" [(ngModel)]="i.pec" /></label>
    </div>
    <p class="muted">Serve il codice fiscale o la partita IVA.</p>
    @if (askAddress()) {
      <app-shop-address-fields
        [address]="billing()"
        prefix="bill"
        label="Indirizzo di fatturazione"
        (countryChanged)="vatChanged.emit()"
      />
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: 1rem;
    }
    p {
      margin: 0;
    }
    .row {
      display: flex;
      gap: 0.8rem;
      flex-wrap: wrap;
    }
    .row .field {
      flex: 1 1 10rem;
    }
  `,
})
export class ShopInvoiceFields {
  readonly invoice = input.required<InvoiceForm>();
  readonly billing = input.required<Address>();
  /** L'indirizzo si chiede solo quando non c'è quello di spedizione. */
  readonly askAddress = input.required<boolean>();
  /** Partita IVA o paese cambiati: l'IVA va ricalcolata. */
  readonly vatChanged = output();
}
