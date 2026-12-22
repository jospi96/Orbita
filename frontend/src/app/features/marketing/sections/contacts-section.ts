import { ChangeDetectionStrategy, Component, inject, input, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  ContactPageResponse,
  ContactResponse,
  StorefrontResponse,
} from '@core/api/generated/models';
import { MarketingService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Downloads } from '@shared/util/download';
import { formatDateTime } from '@shared/util/format';
import { Observable } from 'rxjs';
import { NEWSLETTER_STATUS_LABELS, SOURCE_LABELS } from './marketing-labels';

const SIZE = 20;

/** Iscritti alla newsletter con la prova del consenso: ricerca, invito, disiscrizione, esportazione. */
@Component({
  selector: 'app-contacts-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="page-header">
        <h2>Iscritti ({{ page()?.subscribed ?? 0 }})</h2>
        <div class="actions">
          <button class="btn btn--ghost" type="button" (click)="download()">Esporta CSV</button>
          <button
            class="btn btn--primary"
            type="button"
            [disabled]="!storefronts().length"
            (click)="adding.set(!adding())"
          >
            Aggiungi una persona
          </button>
        </div>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      @if (adding()) {
        <form class="stack" (ngSubmit)="invite()" #f="ngForm">
          <p class="muted">Riceve un'email e diventa iscritta solo quando conferma.</p>
          <div class="row">
            @if (storefronts().length > 1) {
              <label class="field"
                >Insegna
                <select name="storefront" required [(ngModel)]="storefrontId">
                  @for (s of storefronts(); track s.id) {
                    <option [value]="s.id">{{ s.name }}</option>
                  }
                </select>
              </label>
            }
            <label class="field"
              >Email <input name="email" type="email" required [(ngModel)]="email"
            /></label>
            <label class="field"
              >Nome (facoltativo) <input name="firstName" maxlength="100" [(ngModel)]="firstName"
            /></label>
          </div>
          <div class="actions">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || !f.valid">
              Manda l'invito
            </button>
          </div>
        </form>
      }
      <div class="row">
        <label class="field"
          >Cerca
          <input name="q" type="search" [(ngModel)]="q" (ngModelChange)="load(0)" />
        </label>
        <label class="field"
          >Stato
          <select name="status" [(ngModel)]="status" (ngModelChange)="load(0)">
            <option value="">Tutti</option>
            @for (o of statuses; track o[0]) {
              <option [value]="o[0]">{{ o[1] }}</option>
            }
          </select>
        </label>
      </div>
      <table class="table">
        <thead>
          <tr>
            <th scope="col">Email</th>
            <th scope="col">Stato</th>
            <th scope="col">Origine</th>
            <th scope="col">Conferma</th>
            <th scope="col"><span class="visually-hidden">Azioni</span></th>
          </tr>
        </thead>
        <tbody>
          @for (c of page()?.items; track c.id) {
            <tr>
              <td>
                {{ c.email }}
                @if (c.firstName) {
                  <div class="muted">{{ c.firstName }}</div>
                }
              </td>
              <td>
                <span class="badge">{{ statusLabels[c.newsletter] }}</span>
                @if (c.cartRemindersStopped) {
                  <div class="muted">Niente promemoria del carrello</div>
                }
              </td>
              <td>{{ sourceLabels[c.source] }}</td>
              <td>{{ c.confirmedAt ? dateTime(c.confirmedAt) : '' }}</td>
              <td>
                <div class="actions">
                  @if (c.newsletter === 'SUBSCRIBED' || c.newsletter === 'PENDING') {
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="unsubscribe(c)"
                    >
                      Disiscrivi
                    </button>
                  }
                  <button
                    class="btn btn--danger btn--small"
                    type="button"
                    [disabled]="busy()"
                    (click)="remove(c)"
                  >
                    Elimina
                  </button>
                </div>
              </td>
            </tr>
          } @empty {
            <tr>
              <td colspan="5" class="muted">Nessuna persona trovata.</td>
            </tr>
          }
        </tbody>
      </table>
      @if (page(); as p) {
        @if (p.total > size) {
          <div class="actions">
            <button
              class="btn btn--ghost btn--small"
              type="button"
              [disabled]="p.page === 0"
              (click)="load(p.page - 1)"
            >
              Precedenti
            </button>
            <span class="muted"
              >{{ p.page * size + 1 }}-{{ p.page * size + p.items.length }} di {{ p.total }}</span
            >
            <button
              class="btn btn--ghost btn--small"
              type="button"
              [disabled]="(p.page + 1) * size >= p.total"
              (click)="load(p.page + 1)"
            >
              Successivi
            </button>
          </div>
        }
      }
    </div>
  `,
})
export class ContactsSection implements OnInit {
  private readonly api = inject(MarketingService);
  private readonly downloads = inject(Downloads);

  readonly storefronts = input.required<StorefrontResponse[]>();

  protected readonly size = SIZE;
  protected readonly statusLabels = NEWSLETTER_STATUS_LABELS;
  protected readonly sourceLabels = SOURCE_LABELS;
  protected readonly statuses = Object.entries(NEWSLETTER_STATUS_LABELS);
  protected readonly dateTime = formatDateTime;
  protected readonly page = signal<ContactPageResponse | null>(null);
  protected readonly adding = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected q = '';
  protected status: ContactResponse['newsletter'] | '' = '';
  protected storefrontId = '';
  protected email = '';
  protected firstName = '';

  ngOnInit(): void {
    this.load(0);
  }

  protected load(page: number): void {
    const q = this.q;
    this.api
      .marketingContacts({
        page,
        size: SIZE,
        q: q.trim() || undefined,
        newsletter: this.status || undefined,
      })
      .subscribe({
        next: (result) => {
          if (this.q === q) {
            this.page.set(result);
          }
        },
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
  }

  protected invite(): void {
    const body = {
      storefrontId: this.storefrontId || this.storefronts()[0].id,
      email: this.email,
      firstName: this.firstName || undefined,
    };
    this.run(this.api.marketingAddContact({ body }), `Invito mandato a ${this.email}.`, () => {
      this.adding.set(false);
      this.email = '';
      this.firstName = '';
    });
  }

  protected unsubscribe(contact: ContactResponse): void {
    this.run(
      this.api.marketingUnsubscribeContact({ id: contact.id }),
      `${contact.email} non riceverà più la newsletter.`,
    );
  }

  protected remove(contact: ContactResponse): void {
    this.run(this.api.marketingDeleteContact({ id: contact.id }), 'Persona eliminata.');
  }

  protected download(): void {
    this.downloads.save('/api/v1/marketing/contacts/export').subscribe({
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private run(request: Observable<unknown>, done: string, after?: () => void): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.notice.set(done);
        after?.();
        this.load(this.page()?.page ?? 0);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
