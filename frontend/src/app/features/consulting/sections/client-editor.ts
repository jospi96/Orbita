import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ClientContactDto, ClientRequest, ClientResponse } from '@core/api/generated/models';
import { ConsulenzaClientiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { optional } from './labels';
import { cleanVat, VatFields } from './vat-fields';

/** Scheda di un'azienda cliente: dati per la fattura, pagamento e referenti. */
@Component({
  selector: 'app-client-editor',
  imports: [FormsModule, Alert, Modal, VatFields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal
      [label]="client() ? 'Modifica ' + client()!.name : 'Nuovo cliente'"
      (closed)="closed.emit()"
    >
      <form class="stack" (ngSubmit)="save()" #f="ngForm">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        <label class="field">
          Ragione sociale
          <input name="name" required maxlength="200" [(ngModel)]="draft.name" />
        </label>
        <div class="grid-2">
          <label class="field">
            Partita IVA
            <input name="vatId" maxlength="30" [(ngModel)]="draft.vatId" />
          </label>
          <label class="field">
            Codice fiscale
            <input name="taxCode" maxlength="20" [(ngModel)]="draft.taxCode" />
          </label>
          <label class="field">
            Codice SDI
            <input name="sdiCode" pattern="[A-Za-z0-9]{7}" [(ngModel)]="draft.sdiCode" />
          </label>
          <label class="field">
            PEC
            <input name="pec" type="email" email maxlength="200" [(ngModel)]="draft.pec" />
          </label>
        </div>
        <label class="field">
          Indirizzo
          <input name="line" maxlength="300" [(ngModel)]="draft.line" />
        </label>
        <div class="grid-2">
          <label class="field">
            Città
            <input name="city" maxlength="100" [(ngModel)]="draft.city" />
          </label>
          <label class="field">
            CAP
            <input name="postalCode" maxlength="20" [(ngModel)]="draft.postalCode" />
          </label>
          <label class="field">
            Provincia
            <input name="province" maxlength="50" placeholder="MI" [(ngModel)]="draft.province" />
          </label>
          <label class="field">
            Paese
            <input
              name="country"
              required
              pattern="[A-Za-z]{2}"
              placeholder="IT"
              [(ngModel)]="draft.country"
            />
          </label>
          <label class="field">
            Paga entro (giorni)
            <input
              name="paymentDays"
              type="number"
              min="0"
              max="365"
              required
              [(ngModel)]="draft.paymentDays"
            />
          </label>
          <label class="check end">
            <input type="checkbox" name="endOfMonth" [(ngModel)]="draft.endOfMonth" />
            Dalla fine del mese
          </label>
        </div>

        <label class="check">
          <input
            type="checkbox"
            name="ownVat"
            [ngModel]="!!draft.vat"
            (ngModelChange)="toggleVat($event)"
          />
          IVA diversa da quella delle impostazioni, per esempio per un cliente estero
        </label>
        @if (draft.vat; as vat) {
          <app-vat-fields [value]="vat" label="IVA del cliente (%)" />
        }

        <h3>Referenti</h3>
        @for (contact of contacts(); track contact; let i = $index) {
          <div class="grid-2 contact">
            <label class="field">
              Nome
              <input [name]="'cn' + i" required maxlength="150" [(ngModel)]="contact.name" />
            </label>
            <label class="field">
              Ruolo
              <input [name]="'cj' + i" maxlength="100" [(ngModel)]="contact.jobTitle" />
            </label>
            <label class="field">
              Email
              <input
                [name]="'ce' + i"
                type="email"
                email
                maxlength="254"
                [(ngModel)]="contact.email"
              />
            </label>
            <label class="field">
              Telefono
              <input [name]="'cp' + i" type="tel" maxlength="30" [(ngModel)]="contact.phone" />
            </label>
            <div>
              <button class="btn btn--small btn--danger" type="button" (click)="remove(contact)">
                Togli il referente
              </button>
            </div>
          </div>
        }
        <div>
          <button class="btn btn--small" type="button" (click)="add()">
            Aggiungi un referente
          </button>
        </div>

        <label class="field">
          Note
          <textarea name="notes" rows="2" maxlength="2000" [(ngModel)]="draft.notes"></textarea>
        </label>
        @if (client()) {
          <label class="check">
            <input type="checkbox" name="active" [(ngModel)]="draft.active" />
            Cliente attivo
          </label>
        }
        <div class="row">
          <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
            {{ client() ? 'Salva' : 'Aggiungi' }}
          </button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    h3 {
      font-size: 1rem;
    }
    .end {
      align-self: end;
      padding-bottom: 0.6rem;
    }
    .contact {
      padding-bottom: 1rem;
      border-bottom: 1px solid var(--color-border);
    }
  `,
})
export class ClientEditor implements OnInit {
  private readonly api = inject(ConsulenzaClientiService);

  readonly client = input.required<ClientResponse | null>();
  readonly saved = output<ClientResponse>();
  readonly closed = output<void>();

  protected draft: ClientRequest = {
    name: '',
    country: 'IT',
    paymentDays: 30,
    endOfMonth: false,
    active: true,
    contacts: [],
  };
  protected readonly contacts = signal<ClientContactDto[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const c = this.client();
    if (c) {
      this.draft = {
        name: c.name,
        vatId: c.vatId ?? undefined,
        taxCode: c.taxCode ?? undefined,
        sdiCode: c.sdiCode ?? undefined,
        pec: c.pec ?? undefined,
        line: c.line ?? undefined,
        postalCode: c.postalCode ?? undefined,
        city: c.city ?? undefined,
        province: c.province ?? undefined,
        country: c.country,
        paymentDays: c.paymentDays,
        endOfMonth: c.endOfMonth,
        vat: c.vat ? { ...c.vat } : undefined,
        notes: c.notes ?? undefined,
        active: c.active,
        contacts: [],
      };
      this.contacts.set(c.contacts.map((contact) => ({ ...contact })));
    }
  }

  protected toggleVat(own: boolean): void {
    this.draft.vat = own ? { rate: 0, nature: 'N2.1', note: null } : undefined;
  }

  protected add(): void {
    this.contacts.update((list) => [
      ...list,
      { name: '', jobTitle: null, email: null, phone: null },
    ]);
  }

  protected remove(contact: ClientContactDto): void {
    this.contacts.update((list) => list.filter((c) => c !== contact));
  }

  protected save(): void {
    const client = this.client();
    const body: ClientRequest = {
      ...this.draft,
      name: this.draft.name.trim(),
      vatId: optional(this.draft.vatId),
      taxCode: optional(this.draft.taxCode),
      sdiCode: optional(this.draft.sdiCode),
      pec: optional(this.draft.pec),
      line: optional(this.draft.line),
      postalCode: optional(this.draft.postalCode),
      city: optional(this.draft.city),
      province: optional(this.draft.province),
      country: this.draft.country.trim().toUpperCase(),
      vat: this.draft.vat ? cleanVat(this.draft.vat) : undefined,
      notes: optional(this.draft.notes),
      contacts: this.contacts().map((c) => ({
        name: c.name.trim(),
        jobTitle: optional(c.jobTitle) ?? null,
        email: optional(c.email) ?? null,
        phone: optional(c.phone) ?? null,
      })),
    };
    this.busy.set(true);
    this.error.set(null);
    const request = client
      ? this.api.clientCompanyUpdate({ id: client.id, body })
      : this.api.clientCompanyCreate({ body });
    request.subscribe({
      next: (saved) => this.saved.emit(saved),
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
