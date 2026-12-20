import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { InventorySettingsRequest } from '@core/api/generated/models';
import { MagazzinoImpostazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Durata della prenotazione al checkout e addebito delle spedizioni divise. */
@Component({
  selector: 'app-inventory-settings-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="card stack" (ngSubmit)="save()">
      <h2>Impostazioni</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (saved()) {
        <app-alert tone="success">Impostazioni salvate.</app-alert>
      }
      <label class="field">
        Minuti di prenotazione al checkout
        <input
          name="minutes"
          type="number"
          min="1"
          max="240"
          required
          [(ngModel)]="draft.reservationMinutes"
        />
      </label>
      <p class="muted">
        Durante il pagamento la merce resta bloccata per questo tempo, con un timer visibile al
        cliente. Poi torna disponibile.
      </p>
      <label class="check">
        <input name="charge" type="checkbox" [(ngModel)]="draft.chargeSplitShipments" />
        Addebita al cliente le spedizioni in più quando l'ordine parte da più magazzini
      </label>
      <p class="muted">Se attivo, il cliente vede il costo in più prima di pagare.</p>
      <h3>Riordino</h3>
      <label class="field">
        Giorni di vendite per la media
        <input
          name="period"
          type="number"
          min="1"
          max="365"
          required
          [(ngModel)]="draft.reorderPeriodDays"
        />
      </label>
      <label class="field">
        Giorni di scorta di sicurezza
        <input
          name="safety"
          type="number"
          min="0"
          max="365"
          required
          [(ngModel)]="draft.safetyDays"
        />
      </label>
      <p class="muted">
        La quantità suggerita copre i giorni di consegna del fornitore più questi giorni di scorta.
      </p>
      <div>
        <button class="btn btn--primary" type="submit" [disabled]="busy() || !loaded()">
          Salva
        </button>
      </div>
    </form>
  `,
  styles: `
    .check {
      display: flex;
      gap: 0.5rem;
      align-items: center;
    }
  `,
})
export class InventorySettingsSection {
  private readonly api = inject(MagazzinoImpostazioniService);

  protected readonly loaded = signal(false);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);
  protected draft: InventorySettingsRequest = {
    reservationMinutes: 15,
    chargeSplitShipments: false,
  };

  constructor() {
    this.api.inventorySettingsGet().subscribe({
      next: (s) => {
        this.draft = { ...s };
        this.loaded.set(true);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected save(): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    this.api.inventorySettingsUpdate({ body: this.draft }).subscribe({
      next: (s) => {
        this.busy.set(false);
        this.saved.set(true);
        this.draft = { ...s };
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
