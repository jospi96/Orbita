import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LotResponse } from '@core/api/generated/models';
import { MagazzinoGiacenzeService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Lotti con merce, dal primo che scade; filtro per i lotti in scadenza. */
@Component({
  selector: 'app-lots-section',
  imports: [FormsModule, Alert, DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Lotti e scadenze</h2>
      <p class="muted">
        Le vendite prelevano dal lotto che scade prima. Lotti e scadenze si attivano per prodotto
        nella scheda Giacenze.
      </p>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <label class="field">
        Mostra
        <select name="days" [(ngModel)]="days" (ngModelChange)="load()">
          <option [ngValue]="null">Tutti i lotti</option>
          <option [ngValue]="30">In scadenza entro 30 giorni</option>
          <option [ngValue]="90">In scadenza entro 90 giorni</option>
        </select>
      </label>
      <table class="table">
        <thead>
          <tr>
            <th>Variante</th>
            <th>Lotto</th>
            <th>Magazzino</th>
            <th>Scadenza</th>
            <th class="num">Pezzi</th>
          </tr>
        </thead>
        <tbody>
          @for (l of lots(); track l.id) {
            <tr>
              <td>
                <strong>{{ l.variantCode }}</strong>
                <div class="muted">{{ l.title }}</div>
              </td>
              <td>{{ l.lotCode }}</td>
              <td>{{ l.warehouseName }}</td>
              <td>{{ l.expiresOn ? (l.expiresOn | date: 'dd/MM/yyyy') : '—' }}</td>
              <td class="num">{{ l.quantity }}</td>
            </tr>
          } @empty {
            <tr>
              <td colspan="5" class="muted">Nessun lotto.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
  styles: `
    .num {
      text-align: right;
    }
  `,
})
export class LotsSection {
  private readonly api = inject(MagazzinoGiacenzeService);

  protected readonly lots = signal<LotResponse[]>([]);
  protected readonly error = signal<string | null>(null);
  protected days: number | null = null;

  constructor() {
    this.load();
  }

  protected load(): void {
    this.api.stockLots({ expiringWithinDays: this.days }).subscribe({
      next: (list) => this.lots.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
