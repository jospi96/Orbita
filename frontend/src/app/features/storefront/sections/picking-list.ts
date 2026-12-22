import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { PickingListResponse } from '@core/api/generated/models';

/** Merce da prelevare, divisa per magazzino, da stampare per chi prepara gli ordini. */
@Component({
  selector: 'app-picking-list',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="page-header">
        <h2>Lista di prelievo</h2>
        <div class="actions no-print">
          <button class="btn btn--small" type="button" (click)="print()">Stampa</button>
          <button class="btn btn--ghost btn--small" type="button" (click)="closed.emit()">
            Chiudi
          </button>
        </div>
      </div>
      @for (w of list().warehouses; track w.name) {
        <h3>{{ w.name }}</h3>
        <table class="table">
          <thead>
            <tr>
              <th>Pezzi</th>
              <th>Articolo</th>
              <th>Codice</th>
              <th>Ordine</th>
            </tr>
          </thead>
          <tbody>
            @for (l of w.lines; track $index) {
              <tr>
                <td>
                  <strong>{{ l.quantity }}</strong>
                </td>
                <td>
                  {{ l.title }} {{ l.label ? '(' + l.label + ')' : '' }}
                  @if (l.serials.length) {
                    <div class="muted">Numeri di serie: {{ l.serials.join(', ') }}</div>
                  }
                </td>
                <td>{{ l.variantCode }}</td>
                <td>{{ l.orderNumber }}</td>
              </tr>
            }
          </tbody>
        </table>
      } @empty {
        <p>Nessuna merce da prelevare.</p>
      }
      @if (list().offStock.length) {
        <h3>Fuori catalogo, dai preventivi</h3>
        <table class="table">
          <tbody>
            @for (l of list().offStock; track $index) {
              <tr>
                <td>
                  <strong>{{ l.quantity }}</strong>
                </td>
                <td>{{ l.title }} {{ l.label ? '(' + l.label + ')' : '' }}</td>
                <td>{{ l.variantCode }}</td>
                <td>{{ l.orderNumber }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </div>
  `,
})
export class PickingList {
  readonly list = input.required<PickingListResponse>();
  readonly closed = output();

  protected print(): void {
    window.print();
  }
}
