import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { ControlContainer, FormsModule, NgForm } from '@angular/forms';
import { RecipientDto } from '@core/api/generated/models';

export function emptyRecipient(): RecipientDto {
  return {
    name: '',
    taxCode: null,
    vatId: null,
    sdiCode: null,
    pec: null,
    address: { line: '', postalCode: '', city: '', province: null, country: 'IT' },
  };
}

/** I campi lasciati vuoti diventano nulli, come li vuole il backend. */
export function cleanRecipient(recipient: RecipientDto): RecipientDto {
  return {
    ...recipient,
    taxCode: recipient.taxCode || null,
    vatId: recipient.vatId || null,
    sdiCode: recipient.sdiCode || null,
    pec: recipient.pec || null,
    address: {
      ...recipient.address,
      province: recipient.address.province || null,
      country: recipient.address.country.toUpperCase(),
    },
  };
}

/** Campi dell'intestatario di una fattura, dentro il form di chi lo usa. */
@Component({
  selector: 'app-recipient-form',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
  template: `
    @let r = value();
    <div class="stack">
      <label class="field"
        >Ragione sociale o nome e cognome
        <input name="recipientName" required maxlength="200" [(ngModel)]="r.name"
      /></label>
      <div class="row">
        <label class="field"
          >Codice fiscale <input name="recipientTaxCode" maxlength="20" [(ngModel)]="r.taxCode"
        /></label>
        <label class="field"
          >Partita IVA <input name="recipientVatId" maxlength="30" [(ngModel)]="r.vatId"
        /></label>
        <label class="field"
          >Codice destinatario <input name="recipientSdiCode" maxlength="7" [(ngModel)]="r.sdiCode"
        /></label>
        <label class="field"
          >PEC <input name="recipientPec" type="email" maxlength="200" [(ngModel)]="r.pec"
        /></label>
      </div>
      <label class="field"
        >Indirizzo
        <input name="recipientLine" required maxlength="300" [(ngModel)]="r.address.line"
      /></label>
      <div class="row">
        <label class="field"
          >CAP
          <input
            name="recipientPostalCode"
            required
            maxlength="20"
            [(ngModel)]="r.address.postalCode"
        /></label>
        <label class="field"
          >Città <input name="recipientCity" required maxlength="100" [(ngModel)]="r.address.city"
        /></label>
        <label class="field"
          >Provincia
          <input name="recipientProvince" maxlength="50" [(ngModel)]="r.address.province"
        /></label>
        <label class="field"
          >Paese (due lettere)
          <input
            name="recipientCountry"
            required
            minlength="2"
            maxlength="2"
            [(ngModel)]="r.address.country"
        /></label>
      </div>
    </div>
  `,
})
export class RecipientForm {
  /** Bozza modificata sul posto dai campi del form. */
  readonly value = input.required<RecipientDto>();
}
