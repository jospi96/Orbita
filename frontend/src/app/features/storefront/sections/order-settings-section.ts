import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CustomOrderStatusDto, OrderSettingsDto } from '@core/api/generated/models';
import { NegozioOnlineEvasioneEResiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ORDER_STATUS_LABELS } from '@shared/util/order-status';

type Base = CustomOrderStatusDto['baseStatus'];

/** Regole di resi, account cliente e avvisi, e stati che l'azienda aggiunge a quelli base. */
@Component({
  selector: 'app-order-settings-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (settings(); as s) {
      <form class="card stack" (ngSubmit)="saveSettings(s)">
        <h2>Annullo da parte del cliente</h2>
        <label class="field"
          >Minuti dall'ordine in cui il cliente può annullarlo, se non è ancora spedito
          <input
            name="customerCancelMinutes"
            type="number"
            min="0"
            max="10080"
            required
            [(ngModel)]="s.customerCancelMinutes"
          />
          <small>Con 0 il cliente non può annullare da solo.</small>
        </label>

        <h2>Resi</h2>
        <label class="check">
          <input type="checkbox" name="returnsEnabled" [(ngModel)]="s.returnsEnabled" />
          Il cliente può chiedere il reso dalla pagina dell'ordine
        </label>
        <label class="field"
          >Giorni dalla consegna
          <input
            name="returnDays"
            type="number"
            min="1"
            max="365"
            required
            [(ngModel)]="s.returnDays"
        /></label>
        <label class="check">
          <input type="checkbox" name="refundShipping" [(ngModel)]="s.refundShipping" />
          Se rende tutto, proponi di rimborsare anche la spedizione
        </label>
        <label class="field"
          >Istruzioni per spedire il reso (il cliente le riceve quando lo approvi)
          <textarea
            name="returnInstructions"
            rows="3"
            maxlength="2000"
            [(ngModel)]="s.returnInstructions"
          ></textarea>
        </label>

        <h2>Account dei clienti</h2>
        <label class="check">
          <input type="checkbox" name="accountsEnabled" [(ngModel)]="s.accountsEnabled" />
          I clienti possono creare un account
        </label>
        <label class="field"
          >Client ID di Google, per "Accedi con Google" (facoltativo)
          <input name="googleClientId" maxlength="200" [(ngModel)]="s.googleClientId" />
        </label>
        <p class="muted">
          Si crea su console.cloud.google.com, in "API e servizi", "Credenziali", come applicazione
          web, con il dominio del negozio tra le origini autorizzate.
        </p>

        <h2>Avvisi sugli ordini</h2>
        <label class="check">
          <input type="checkbox" name="notifyEmail" [(ngModel)]="s.notifyEmail" /> Email
        </label>
        <label class="check">
          <input type="checkbox" name="notifySms" [(ngModel)]="s.notifySms" /> SMS
        </label>
        <label class="check">
          <input type="checkbox" name="notifyWhatsapp" [(ngModel)]="s.notifyWhatsapp" /> WhatsApp
        </label>
        <p class="muted">Un canale funziona solo se è attivo anche sulla piattaforma.</p>
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
          @if (saved()) {
            <span role="status">Salvato.</span>
          }
        </div>
      </form>
    }

    <div class="card stack">
      <div class="page-header">
        <h2>Stati dell'azienda</h2>
        <button class="btn btn--primary" type="button" (click)="create()">Nuovo stato</button>
      </div>
      <p class="muted">
        Uno stato dell'azienda precisa uno di quelli base, per esempio "In produzione" dentro "In
        preparazione".
      </p>
      <table class="table">
        <tbody>
          @for (s of statuses(); track s.id) {
            <tr>
              <td>
                @if (s.color) {
                  <span class="dot" [style.background]="s.color"></span>
                }
                <strong>{{ s.name }}</strong>
                <span class="muted">&ngsp;· dentro "{{ label(s.baseStatus) }}"</span>
                @if (!s.active) {
                  <span class="badge">Disattivo</span>
                }
                @if (!s.visibleToCustomer) {
                  <span class="badge">Interno</span>
                }
              </td>
              <td class="actions">
                <button class="btn btn--small btn--ghost" type="button" (click)="edit(s)">
                  Modifica
                </button>
                <button class="btn btn--small btn--ghost" type="button" (click)="remove(s)">
                  Elimina
                </button>
              </td>
            </tr>
          } @empty {
            <tr>
              <td>Nessuno stato aggiunto.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    @if (draft(); as d) {
      <form class="card stack" (ngSubmit)="save(d)">
        <h2>{{ d.id ? 'Modifica stato' : 'Nuovo stato' }}</h2>
        <div class="row">
          <label class="field"
            >Nome <input name="name" required maxlength="60" [(ngModel)]="d.name"
          /></label>
          <label class="field"
            >Dentro lo stato
            <select name="base" [disabled]="!!d.id" [(ngModel)]="d.baseStatus">
              @for (b of bases; track b) {
                <option [value]="b">{{ label(b) }}</option>
              }
            </select>
          </label>
          <label class="field"
            >Colore <input name="color" type="color" [(ngModel)]="d.color"
          /></label>
          <label class="field"
            >Ordine <input name="position" type="number" [(ngModel)]="d.position"
          /></label>
        </div>
        <label class="check">
          <input type="checkbox" name="visible" [(ngModel)]="d.visibleToCustomer" /> Lo vede anche
          il cliente
        </label>
        <label class="check">
          <input type="checkbox" name="active" [(ngModel)]="d.active" /> Attivo
        </label>
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
          <button class="btn btn--ghost" type="button" (click)="draft.set(null)">Annulla</button>
        </div>
      </form>
    }
  `,
  styles: `
    .dot {
      display: inline-block;
      width: 0.8rem;
      height: 0.8rem;
      border-radius: 50%;
      margin-right: 0.3rem;
    }
    .card {
      margin-bottom: 1rem;
    }
  `,
})
export class OrderSettingsSection implements OnInit {
  private readonly api = inject(NegozioOnlineEvasioneEResiService);

  protected readonly settings = signal<OrderSettingsDto | null>(null);
  protected readonly statuses = signal<CustomOrderStatusDto[]>([]);
  protected readonly draft = signal<CustomOrderStatusDto | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly bases = Object.keys(ORDER_STATUS_LABELS) as Base[];

  ngOnInit(): void {
    this.api.shopFulfillmentSettings().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (e: unknown) => this.fail(e),
    });
    this.load();
  }

  protected label(status: Base): string {
    return ORDER_STATUS_LABELS[status];
  }

  protected saveSettings(settings: OrderSettingsDto): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    const body = {
      ...settings,
      returnInstructions: settings.returnInstructions || null,
      googleClientId: settings.googleClientId?.trim() || null,
    };
    this.api.shopFulfillmentUpdateSettings({ body }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.saved.set(true);
        this.settings.set(updated);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected create(): void {
    this.draft.set({
      id: null,
      name: '',
      baseStatus: 'PROCESSING',
      color: '#4a6fa5',
      visibleToCustomer: true,
      position: this.statuses().length + 1,
      active: true,
    });
  }

  protected edit(status: CustomOrderStatusDto): void {
    this.draft.set({ ...status, color: status.color ?? '#4a6fa5' });
  }

  protected save(draft: CustomOrderStatusDto): void {
    this.busy.set(true);
    this.error.set(null);
    const request = draft.id
      ? this.api.shopFulfillmentUpdateStatus({ id: draft.id, body: draft })
      : this.api.shopFulfillmentCreateStatus({ body: draft });
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.draft.set(null);
        this.load();
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected remove(status: CustomOrderStatusDto): void {
    this.error.set(null);
    this.api.shopFulfillmentDeleteStatus({ id: status.id! }).subscribe({
      next: () => this.load(),
      error: (e: unknown) => this.fail(e),
    });
  }

  private load(): void {
    this.api.shopFulfillmentStatuses().subscribe({
      next: (list) => this.statuses.set(list),
      error: (e: unknown) => this.fail(e),
    });
  }

  private fail(e: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(e));
  }
}
