import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SeriesResponse, StorefrontResponse } from '@core/api/generated/models';
import {
  FatturazioneImpostazioniService,
  NegozioOnlineGestioneService,
} from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { DOCUMENT_TYPE_LABELS } from '@shared/util/billing-labels';

interface SeriesDraft {
  id: string | null;
  name: string;
  type: SeriesResponse['type'];
  storefrontId: string;
  pattern: string;
  yearlyReset: boolean;
  nextNumber: number;
}

/** Sezionali: come si numerano fatture e note di credito, anche separate per insegna. */
@Component({
  selector: 'app-series-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="page-header">
        <h2>Sezionali</h2>
        <button class="btn btn--primary" type="button" (click)="create()">Nuovo sezionale</button>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <p class="muted">
        Un sezionale numera un tipo di documento, per tutte le insegne oppure per una sola.
      </p>
      <table class="table">
        <tbody>
          @for (s of series(); track s.id) {
            <tr>
              <td>
                <strong>{{ s.name }}</strong><br />
                <span class="muted">{{ typeLabels[s.type] }}, {{ storefrontName(s) }}</span>
              </td>
              <td>Prossimo numero: {{ s.preview }}</td>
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
              <td>I primi sezionali nascono quando salvi i dati fiscali.</td>
            </tr>
          }
        </tbody>
      </table>
      @if (draft(); as d) {
        <form class="stack" (ngSubmit)="save(d)">
          <h3>{{ d.id ? 'Modifica sezionale' : 'Nuovo sezionale' }}</h3>
          <div class="row">
            <label class="field"
              >Nome <input name="name" required maxlength="60" [(ngModel)]="d.name"
            /></label>
            <label class="field"
              >Documenti
              <select name="type" [disabled]="!!d.id" [(ngModel)]="d.type">
                <option value="INVOICE">Fatture</option>
                <option value="CREDIT_NOTE">Note di credito</option>
              </select>
            </label>
            <label class="field"
              >Insegna
              <select name="storefront" [(ngModel)]="d.storefrontId">
                <option value="">Tutte le insegne</option>
                @for (s of storefronts(); track s.id) {
                  <option [value]="s.id">{{ s.name }}</option>
                }
              </select>
            </label>
          </div>
          <div class="row">
            <label class="field"
              >Formato del numero
              <input name="pattern" required maxlength="20" [(ngModel)]="d.pattern"
            /></label>
            <label class="field"
              >Prossimo numero
              <input name="nextNumber" type="number" min="1" required [(ngModel)]="d.nextNumber"
            /></label>
          </div>
          <p class="muted">{{ hint }}</p>
          <label class="check">
            <input type="checkbox" name="yearlyReset" [(ngModel)]="d.yearlyReset" />
            Riparte da 1 ogni anno
          </label>
          <div class="actions">
            <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
            <button class="btn btn--ghost" type="button" (click)="draft.set(null)">Annulla</button>
          </div>
        </form>
      }
    </div>
  `,
})
export class SeriesSection implements OnInit {
  private readonly api = inject(FatturazioneImpostazioniService);
  private readonly shopApi = inject(NegozioOnlineGestioneService);
  private readonly session = inject(AuthSession);

  protected readonly series = signal<SeriesResponse[]>([]);
  protected readonly storefronts = signal<StorefrontResponse[]>([]);
  protected readonly draft = signal<SeriesDraft | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly typeLabels = DOCUMENT_TYPE_LABELS;
  /** Fuori dal template, dove le graffe sarebbero un'espressione. */
  protected readonly hint =
    'Usa {n} per il numero e {yyyy} per l’anno, per esempio WEB{n}/{yyyy}. Il numero può avere al massimo 20 caratteri.';

  ngOnInit(): void {
    this.load();
    if (this.session.canAny(['STOREFRONT_MANAGE', 'INVOICES_MANAGE'])) {
      this.shopApi.shopAdminList().subscribe({
        next: (list) => this.storefronts.set(list),
        error: (e: unknown) => this.fail(e),
      });
    }
  }

  protected storefrontName(series: SeriesResponse): string {
    if (!series.storefrontId) {
      return 'tutte le insegne';
    }
    return this.storefronts().find((s) => s.id === series.storefrontId)?.name ?? 'una sola insegna';
  }

  protected create(): void {
    this.draft.set({
      id: null,
      name: '',
      type: 'INVOICE',
      storefrontId: '',
      pattern: 'WEB{n}/{yyyy}',
      yearlyReset: true,
      nextNumber: 1,
    });
  }

  protected edit(series: SeriesResponse): void {
    this.draft.set({ ...series, storefrontId: series.storefrontId ?? '' });
  }

  protected save(draft: SeriesDraft): void {
    this.busy.set(true);
    this.error.set(null);
    const body = {
      name: draft.name,
      type: draft.type,
      storefrontId: draft.storefrontId || undefined,
      pattern: draft.pattern,
      yearlyReset: draft.yearlyReset,
      nextNumber: draft.nextNumber,
    };
    const request = draft.id
      ? this.api.billingSettingsUpdateSeries({ id: draft.id, body })
      : this.api.billingSettingsCreateSeries({ body });
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.draft.set(null);
        this.load();
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected remove(series: SeriesResponse): void {
    this.error.set(null);
    this.api.billingSettingsDeleteSeries({ id: series.id }).subscribe({
      next: () => this.load(),
      error: (e: unknown) => this.fail(e),
    });
  }

  private load(): void {
    this.api.billingSettingsSeries().subscribe({
      next: (list) => this.series.set(list),
      error: (e: unknown) => this.fail(e),
    });
  }

  private fail(e: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(e));
  }
}
