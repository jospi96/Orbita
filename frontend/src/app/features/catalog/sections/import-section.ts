import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { ImportReportResponse } from '@core/api/generated/models';
import { CatalogoImportCsvService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Esempio scaricabile, con il punto e virgola di Excel italiano. */
const TEMPLATE = [
  'codice_prodotto;tipo;marchio;aliquota_iva;stato;categorie;titolo_it;descrizione_it;codice_variante;barcode;prezzo;attributi',
  'TSHIRT;FISICO;Orbita Wear;22;PUBBLICATO;Abbigliamento > T-shirt;T-shirt;Cotone;TSHIRT-M-BIANCO;;19,90;Taglia=M|Colore=Bianco',
  'TSHIRT;;;22;;;;;TSHIRT-L-BIANCO;;19,90;Taglia=L|Colore=Bianco',
  'EBOOK;VIRTUALE;;4;BOZZA;Libri;Manuale;;EBOOK;;9,90;',
].join('\n');

/** Import del catalogo: anteprima obbligatoria, poi conferma se non ci sono errori. */
@Component({
  selector: 'app-import-section',
  imports: [Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Import da CSV</h2>
      <p class="muted">
        Una riga per variante. Colonne obbligatorie: codice_prodotto, codice_variante, prezzo,
        aliquota_iva. Titoli e descrizioni per lingua con titolo_it, titolo_en... Marchi, attributi
        e categorie mancanti vengono creati.
        <a [href]="templateUrl" download="catalogo-esempio.csv">Scarica un esempio</a>
      </p>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <label class="field">
        File CSV
        <input type="file" accept=".csv,text/csv" (change)="pick($event)" />
      </label>
      <div class="row">
        <button
          class="btn btn--ghost"
          type="button"
          [disabled]="!file() || busy()"
          (click)="preview()"
        >
          Anteprima
        </button>
        <button
          class="btn btn--primary"
          type="button"
          [disabled]="!canApply() || busy()"
          (click)="apply()"
        >
          Importa
        </button>
      </div>
      @if (report(); as r) {
        @if (r.applied) {
          <app-alert tone="success">Import completato.</app-alert>
        } @else if (r.errors.length) {
          <app-alert>Il file ha {{ r.errors.length }} errori: correggili e riprova.</app-alert>
        } @else {
          <app-alert tone="info">Anteprima pronta: niente e' stato ancora salvato.</app-alert>
        }
        <ul class="summary">
          <li>{{ r.rows }} righe lette</li>
          <li>Prodotti: {{ r.productsCreated }} nuovi, {{ r.productsUpdated }} aggiornati</li>
          <li>Varianti: {{ r.variantsCreated }} nuove, {{ r.variantsUpdated }} aggiornate</li>
          @if (r.brandsCreated.length) {
            <li>Nuovi marchi: {{ r.brandsCreated.join(', ') }}</li>
          }
          @if (r.attributeValuesCreated.length) {
            <li>Nuovi valori: {{ r.attributeValuesCreated.join(', ') }}</li>
          }
          @if (r.categoriesCreated.length) {
            <li>Nuove categorie: {{ r.categoriesCreated.join(', ') }}</li>
          }
        </ul>
        @if (r.errors.length) {
          <table class="table">
            <thead>
              <tr>
                <th>Riga</th>
                <th>Errore</th>
              </tr>
            </thead>
            <tbody>
              @for (e of r.errors; track $index) {
                <tr>
                  <td>{{ e.row }}</td>
                  <td>{{ e.message }}</td>
                </tr>
              }
            </tbody>
          </table>
        }
      }
    </div>
  `,
  styles: `
    .summary {
      margin: 0;
      padding-left: 1.1rem;
    }
  `,
})
export class ImportSection {
  private readonly api = inject(CatalogoImportCsvService);

  protected readonly templateUrl = 'data:text/csv;charset=utf-8,' + encodeURIComponent(TEMPLATE);
  protected readonly file = signal<File | null>(null);
  protected readonly report = signal<ImportReportResponse | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  /** Si importa solo dopo un'anteprima senza errori dello stesso file. */
  protected canApply(): boolean {
    const r = this.report();
    return !!this.file() && !!r && !r.applied && r.errors.length === 0;
  }

  protected pick(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.file.set(input.files?.[0] ?? null);
    this.report.set(null);
    this.error.set(null);
  }

  protected preview(): void {
    this.send((file) => this.api.productImportPreview({ body: { file } }));
  }

  protected apply(): void {
    this.send((file) => this.api.productImportApply({ body: { file } }));
  }

  private send(
    call: (file: File) => ReturnType<CatalogoImportCsvService['productImportPreview']>,
  ): void {
    const file = this.file();
    if (!file) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    call(file).subscribe({
      next: (r) => {
        this.busy.set(false);
        this.report.set(r);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.report.set(null);
        this.error.set(problemMessage(e));
      },
    });
  }
}
