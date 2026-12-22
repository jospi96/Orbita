import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ClientResponse,
  ConsultantOption,
  OfferRequest,
  OfferResponse,
} from '@core/api/generated/models';
import {
  ConsulenzaClientiService,
  ConsulenzaImpostazioniService,
  ConsulenzaOfferteService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { formatDate, formatDateTime, isoDay } from '@shared/util/format';
import { Observable, forkJoin } from 'rxjs';
import { offerBadge, offerLabel, optional } from './labels';
import { WorkLine, emptyLine } from './work-line';
import { WorkLines } from './work-lines';

interface OfferForm {
  clientId: string;
  managerId?: string;
  contactName: string;
  contactEmail: string;
  title: string;
  startsOn: string;
  endsOn: string;
  validUntil: string;
  message: string;
  terms: string;
  internalNote: string;
}

/** Scrive un'offerta, la manda al cliente e ne mostra la risposta. */
@Component({
  selector: 'app-offer-editor',
  imports: [FormsModule, Alert, WorkLines],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <div class="page-header">
        <h2>
          {{ offer() ? 'Offerta ' + offer()!.number : 'Nuova offerta' }}
          @if (offer(); as o) {
            <span [class]="badge(o)">{{ label(o) }}</span>
          }
        </h2>
        <button class="btn btn--ghost" type="button" (click)="closed.emit()">
          Torna alle offerte
        </button>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (offer(); as o) {
        <div class="card stack">
          @switch (o.status) {
            @case ('DRAFT') {
              <p>
                @if (o.sentAt) {
                  Le modifiche non sono ancora arrivate al cliente: rimanda l’offerta.
                } @else {
                  Il cliente non la vede ancora: mandala quando è pronta.
                }
              </p>
            }
            @case ('SENT') {
              <p>Mandata a {{ o.contactEmail }} il {{ dateTime(o.sentAt!) }}.</p>
            }
            @case ('ACCEPTED') {
              <p>
                Accettata il {{ dateTime(o.answeredAt!) }}. {{ o.answeredBy }}. La commessa è già
                pronta.
              </p>
            }
            @case ('DECLINED') {
              <p>
                Rifiutata il {{ dateTime(o.answeredAt!) }}. {{ o.answeredBy }}.
                @if (o.declineReason) {
                  Motivo: {{ o.declineReason }}
                }
              </p>
            }
            @case ('CANCELLED') {
              <p>Annullata: il link del cliente non vale più.</p>
            }
          }
          <div class="row">
            <button class="btn" type="button" (click)="download(o)">Scarica il PDF</button>
            @if (o.status === 'SENT') {
              <button class="btn" type="button" (click)="copyLink(o)">
                Copia il link del cliente
              </button>
            }
            @if (o.status === 'ACCEPTED') {
              <button class="btn" type="button" (click)="openProjects.emit()">
                Vai alle commesse
              </button>
            }
            @if (o.status === 'DRAFT' || o.status === 'SENT') {
              <button
                class="btn btn--ghost"
                type="button"
                [disabled]="busy()"
                (click)="record(o, true)"
              >
                Segna come accettata
              </button>
              <button
                class="btn btn--ghost"
                type="button"
                [disabled]="busy()"
                (click)="record(o, false)"
              >
                Segna come rifiutata
              </button>
            }
          </div>
        </div>
      }
      @if (form(); as v) {
        <form class="stack" #f="ngForm" (ngSubmit)="save(false)">
          <fieldset class="card stack" [disabled]="locked()">
            <legend>Cliente</legend>
            @if (!clients().length) {
              <p class="muted">Aggiungi prima un’azienda dalla scheda Clienti.</p>
            }
            <div class="grid-2">
              <label class="field">
                Azienda
                <select
                  name="clientId"
                  required
                  [(ngModel)]="v.clientId"
                  (ngModelChange)="useClient($event)"
                >
                  <option value="" disabled>Scegli</option>
                  @for (c of clients(); track c.id) {
                    <option [value]="c.id">{{ c.name }}</option>
                  }
                </select>
              </label>
              <label class="field">
                Referente
                <input
                  name="contactName"
                  required
                  maxlength="150"
                  list="offer-contacts"
                  [(ngModel)]="v.contactName"
                  (ngModelChange)="useContact($event)"
                />
              </label>
              <label class="field">
                Email
                <input
                  name="contactEmail"
                  type="email"
                  required
                  email
                  maxlength="254"
                  [(ngModel)]="v.contactEmail"
                />
              </label>
            </div>
            <datalist id="offer-contacts">
              @for (c of client()?.contacts ?? []; track $index) {
                <option [value]="c.name"></option>
              }
            </datalist>
          </fieldset>

          <fieldset class="card stack" [disabled]="locked()">
            <legend>Lavoro</legend>
            <label class="field">
              Oggetto
              <input name="title" required maxlength="200" [(ngModel)]="v.title" />
            </label>
            <label class="field manager">
              Responsabile, anche della commessa che ne nasce
              <select name="managerId" [(ngModel)]="v.managerId">
                <option [ngValue]="undefined">Nessuno</option>
                @for (c of managers(); track c.id) {
                  <option [ngValue]="c.id">{{ c.name }}</option>
                }
              </select>
            </label>
            <app-work-lines [(lines)]="lines" [consultants]="consultants()" [disabled]="locked()" />
          </fieldset>

          <fieldset class="card stack" [disabled]="locked()">
            <legend>Condizioni</legend>
            <div class="grid-3">
              <label class="field">
                Dal
                <input name="startsOn" type="date" [(ngModel)]="v.startsOn" />
              </label>
              <label class="field">
                Al
                <input name="endsOn" type="date" [(ngModel)]="v.endsOn" />
              </label>
              <label class="field">
                Valida fino al
                <input name="validUntil" type="date" required [(ngModel)]="v.validUntil" />
              </label>
            </div>
            <label class="field">
              Messaggio per il cliente
              <textarea name="message" rows="3" maxlength="2000" [(ngModel)]="v.message"></textarea>
            </label>
            <label class="field">
              Condizioni
              <textarea name="terms" rows="4" maxlength="4000" [(ngModel)]="v.terms"></textarea>
            </label>
            <label class="field">
              Nota interna, il cliente non la vede
              <textarea
                name="internalNote"
                rows="2"
                maxlength="2000"
                [(ngModel)]="v.internalNote"
              ></textarea>
            </label>
          </fieldset>

          @if (!locked()) {
            <div class="row">
              <button
                class="btn btn--primary"
                type="button"
                [disabled]="busy() || f.invalid || !complete()"
                (click)="save(true)"
              >
                {{ offer()?.sentAt ? 'Salva e rimanda' : 'Salva e manda al cliente' }}
              </button>
              <button class="btn" type="submit" [disabled]="busy() || f.invalid || !complete()">
                Salva la bozza
              </button>
              @if (offer(); as o) {
                <button
                  class="btn btn--ghost btn--danger"
                  type="button"
                  [disabled]="busy()"
                  (click)="cancel(o)"
                >
                  Annulla l’offerta
                </button>
              }
            </div>
          }
        </form>
      }
    </div>
  `,
  styles: `
    .manager {
      max-width: 24rem;
    }
    .grid-3 {
      display: grid;
      gap: 1rem;
      grid-template-columns: repeat(auto-fit, minmax(11rem, 1fr));
    }
  `,
})
export class OfferEditor implements OnInit {
  private readonly api = inject(ConsulenzaOfferteService);
  private readonly clientsApi = inject(ConsulenzaClientiService);
  private readonly settingsApi = inject(ConsulenzaImpostazioniService);
  private readonly downloads = inject(Downloads);

  /** Offerta da aprire; nulla per scriverne una nuova. */
  readonly initial = input.required<OfferResponse | null>();
  readonly closed = output<void>();
  readonly openProjects = output<void>();

  protected readonly offer = signal<OfferResponse | null>(null);
  protected readonly form = signal<OfferForm | null>(null);
  protected readonly lines = signal<WorkLine[]>([emptyLine()]);
  protected readonly allClients = signal<ClientResponse[]>([]);
  protected readonly consultants = signal<ConsultantOption[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly label = offerLabel;
  protected readonly badge = offerBadge;
  protected readonly dateTime = formatDateTime;

  protected readonly clients = computed(() =>
    this.allClients().filter((c) => c.active || c.id === this.offer()?.clientId),
  );
  protected readonly managers = computed(() =>
    this.consultants().filter((c) => c.active || c.id === this.offer()?.managerId),
  );
  protected readonly locked = computed(() => {
    const status = this.offer()?.status;
    return status === 'ACCEPTED' || status === 'CANCELLED';
  });
  protected readonly complete = computed(
    () =>
      this.lines().length > 0 &&
      this.lines().every((l) => l.description.trim() && l.rate !== null && (l.quantity ?? 0) > 0),
  );

  ngOnInit(): void {
    forkJoin({
      clients: this.clientsApi.clientCompanyList(),
      consultants: this.settingsApi.consultingSettingsConsultants(),
      settings: this.settingsApi.consultingSettingsSettings(),
    }).subscribe({
      next: ({ clients, consultants, settings }) => {
        this.allClients.set(clients);
        this.consultants.set(consultants);
        const offer = this.initial();
        if (offer) {
          this.show(offer);
          return;
        }
        const validUntil = new Date();
        validUntil.setDate(validUntil.getDate() + settings.offerValidDays);
        this.form.set({
          clientId: '',
          contactName: '',
          contactEmail: '',
          title: '',
          startsOn: '',
          endsOn: '',
          validUntil: isoDay(validUntil),
          message: '',
          terms: settings.offerTerms ?? '',
          internalNote: '',
        });
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected client(): ClientResponse | undefined {
    return this.allClients().find((c) => c.id === this.form()?.clientId);
  }

  /** Il primo referente dell'azienda, da cambiare se serve. */
  protected useClient(id: string): void {
    const contact = this.allClients().find((c) => c.id === id)?.contacts[0];
    this.patch({ contactName: contact?.name ?? '', contactEmail: contact?.email ?? '' });
  }

  protected useContact(name: string): void {
    const email = this.client()?.contacts.find((c) => c.name === name)?.email;
    if (email) {
      this.patch({ contactEmail: email });
    }
  }

  protected save(send: boolean): void {
    const form = this.form();
    if (!form) {
      return;
    }
    const body: OfferRequest = {
      clientId: form.clientId,
      managerId: form.managerId,
      contactName: form.contactName.trim(),
      contactEmail: form.contactEmail.trim(),
      title: form.title.trim(),
      startsOn: optional(form.startsOn),
      endsOn: optional(form.endsOn),
      validUntil: form.validUntil,
      message: optional(form.message),
      terms: optional(form.terms),
      internalNote: optional(form.internalNote),
      lines: this.lines().map((l) => ({
        employeeId: l.employeeId,
        description: l.description.trim(),
        unit: l.unit,
        rate: l.rate ?? 0,
        quantity: l.quantity ?? 0,
      })),
    };
    const id = this.offer()?.id;
    this.run(id ? this.api.offerUpdate({ id, body }) : this.api.offerCreate({ body }), (saved) => {
      this.show(saved);
      if (send) {
        this.send(saved);
      } else {
        this.notice.set('Bozza salvata.');
      }
    });
  }

  protected record(offer: OfferResponse, accepted: boolean): void {
    const question = accepted
      ? `Segnare l’offerta ${offer.number} come accettata? Nasce subito la commessa.`
      : `Segnare l’offerta ${offer.number} come rifiutata?`;
    if (confirm(question)) {
      this.run(this.api.offerRecordOutcome({ id: offer.id, body: { accepted } }), (saved) =>
        this.show(saved),
      );
    }
  }

  protected cancel(offer: OfferResponse): void {
    if (confirm(`Annullare l’offerta ${offer.number}? Il link del cliente non varrà più.`)) {
      this.run(this.api.offerCancel({ id: offer.id }), (saved) => this.show(saved));
    }
  }

  protected download(offer: OfferResponse): void {
    this.downloads
      .save(ConsulenzaOfferteService.OfferPdfPath.replace('{id}', offer.id))
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }

  protected copyLink(offer: OfferResponse): void {
    // Senza un indirizzo configurato vale quello da cui si sta lavorando.
    const link = offer.url ?? `${location.origin}/offerta/${offer.token}`;
    void navigator.clipboard
      .writeText(link)
      .then(() => this.notice.set('Link copiato.'))
      .catch(() => this.notice.set(`Link dell’offerta: ${link}`));
  }

  private send(offer: OfferResponse): void {
    this.run(this.api.offerSend({ id: offer.id }), (sent) => {
      this.show(sent);
      this.notice.set(
        sent.url
          ? `Offerta in partenza per ${sent.contactEmail}, valida fino al ${formatDate(sent.validUntil)}.`
          : `Offerta in partenza per ${sent.contactEmail} con il solo PDF: l’indirizzo dell’app non è configurato. Copia il link e mandalo tu.`,
      );
    });
  }

  private patch(change: Partial<OfferForm>): void {
    this.form.update((form) => (form ? { ...form, ...change } : form));
  }

  private show(offer: OfferResponse): void {
    this.offer.set(offer);
    this.form.set({
      clientId: offer.clientId,
      managerId: offer.managerId ?? undefined,
      contactName: offer.contactName,
      contactEmail: offer.contactEmail,
      title: offer.title,
      startsOn: offer.startsOn ?? '',
      endsOn: offer.endsOn ?? '',
      validUntil: offer.validUntil,
      message: offer.message ?? '',
      terms: offer.terms ?? '',
      internalNote: offer.internalNote ?? '',
    });
    this.lines.set(
      offer.lines.map((l) => ({
        employeeId: l.employeeId ?? undefined,
        description: l.description,
        unit: l.unit,
        rate: l.rate,
        quantity: l.quantity,
        startsOn: '',
        endsOn: '',
      })),
    );
  }

  private run(request: Observable<OfferResponse>, done: (offer: OfferResponse) => void): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: (offer) => {
        this.busy.set(false);
        done(offer);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
