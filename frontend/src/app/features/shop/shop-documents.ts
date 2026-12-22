import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { CustomerDocumentResponse } from '@core/api/generated/models';
import { NegozioDocumentiDellOrdineService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { DOCUMENT_TYPE_LABELS } from '@shared/util/billing-labels';
import { Downloads } from '@shared/util/download';
import { ShopState } from './shop.state';

/** Fatture e note di credito dell'ordine, da scaricare in PDF. Non mostra nulla se non ce ne sono. */
@Component({
  selector: 'app-shop-documents',
  imports: [Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as message) {
      <app-alert>{{ message }}</app-alert>
    }
    @if (documents().length) {
      <div class="card stack">
        <h2>Fatture</h2>
        @for (d of documents(); track d.id) {
          <div class="line">
            <span
              >{{ labels[d.type] }} {{ d.number }},
              {{ shop.format({ amount: d.total, currency: 'EUR' }) }}</span
            >
            <button class="btn btn--small btn--ghost" type="button" (click)="download(d)">
              Scarica il PDF
            </button>
          </div>
        }
        <p class="muted">
          È una copia di cortesia: l'originale è la fattura elettronica, che trovi anche nella tua
          area riservata dell'Agenzia delle Entrate.
        </p>
      </div>
    }
  `,
  styles: `
    .line {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1rem;
    }
    .card {
      margin-bottom: 1rem;
    }
  `,
})
export class ShopDocuments {
  protected readonly shop = inject(ShopState);
  private readonly api = inject(NegozioDocumentiDellOrdineService);
  private readonly downloads = inject(Downloads);

  readonly token = input.required<string>();
  protected readonly documents = signal<CustomerDocumentResponse[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly labels = DOCUMENT_TYPE_LABELS;

  constructor() {
    effect(() => {
      const token = this.token();
      untracked(() =>
        this.api.customerDocumentList({ token }).subscribe({
          next: (documents) => this.documents.set(documents),
          error: (e: unknown) => this.error.set(problemMessage(e)),
        }),
      );
    });
  }

  protected download(document: CustomerDocumentResponse): void {
    this.error.set(null);
    const path = NegozioDocumentiDellOrdineService.CustomerDocumentPdfPath.replace(
      '{token}',
      encodeURIComponent(this.token()),
    ).replace('{id}', document.id);
    this.downloads
      .save(path)
      .subscribe({ error: (e: unknown) => this.error.set(problemMessage(e)) });
  }
}
