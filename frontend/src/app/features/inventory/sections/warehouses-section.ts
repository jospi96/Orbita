import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { WarehouseRequest, WarehouseResponse } from '@core/api/generated/models';
import { MagazzinoMagazziniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

function emptyDraft(priority: number): WarehouseRequest {
  return { name: '', address: undefined, sellOnline: true, priority, active: true };
}

/**
 * Magazzini: solo quelli attivi con "vendita online" contano per il negozio; la priorita' piu'
 * bassa e' il primo da cui si preleva.
 */
@Component({
  selector: 'app-warehouses-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Magazzini</h2>
      <p class="muted">
        Il negozio vende solo la merce dei magazzini con "Vendita online". Se il primo non basta,
        l'ordine si divide e parte anche dai successivi, in ordine di priorita'.
      </p>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <table class="table">
        <thead>
          <tr>
            <th>Priorità</th>
            <th>Nome</th>
            <th>Indirizzo</th>
            <th>Vendita online</th>
            <th>Attivo</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          @for (w of warehouses(); track w.id) {
            @if (editing() === w.id) {
              <tr>
                <td>
                  <input
                    class="narrow"
                    type="number"
                    min="0"
                    aria-label="Priorità"
                    [(ngModel)]="draft.priority"
                  />
                </td>
                <td><input aria-label="Nome" maxlength="100" [(ngModel)]="draft.name" /></td>
                <td>
                  <input aria-label="Indirizzo" maxlength="300" [(ngModel)]="draft.address" />
                </td>
                <td>
                  <input
                    type="checkbox"
                    aria-label="Vendita online"
                    [(ngModel)]="draft.sellOnline"
                  />
                </td>
                <td><input type="checkbox" aria-label="Attivo" [(ngModel)]="draft.active" /></td>
                <td class="actions">
                  <button class="btn btn--small btn--primary" type="button" (click)="save(w)">
                    Salva
                  </button>
                  <button
                    class="btn btn--small btn--ghost"
                    type="button"
                    (click)="editing.set(null)"
                  >
                    Annulla
                  </button>
                </td>
              </tr>
            } @else {
              <tr>
                <td>{{ w.priority }}</td>
                <td>{{ w.name }}</td>
                <td>{{ w.address ?? '' }}</td>
                <td>{{ w.sellOnline ? 'Sì' : 'No' }}</td>
                <td>{{ w.active ? 'Sì' : 'No' }}</td>
                <td class="actions">
                  <button class="btn btn--small btn--ghost" type="button" (click)="edit(w)">
                    Modifica
                  </button>
                </td>
              </tr>
            }
          } @empty {
            <tr>
              <td colspan="6" class="muted">Nessun magazzino: creane uno per caricare la merce.</td>
            </tr>
          }
        </tbody>
      </table>
      <form class="row" (ngSubmit)="create()">
        <label class="field">
          Nuovo magazzino
          <input name="name" required maxlength="100" [(ngModel)]="created.name" />
        </label>
        <label class="field">
          Priorità
          <input
            class="narrow"
            name="priority"
            type="number"
            min="0"
            [(ngModel)]="created.priority"
          />
        </label>
        <label class="check">
          <input name="sellOnline" type="checkbox" [(ngModel)]="created.sellOnline" />
          Vendita online
        </label>
        <button class="btn btn--primary" type="submit" [disabled]="busy() || !created.name.trim()">
          Aggiungi
        </button>
      </form>
    </div>
  `,
  styles: `
    .actions {
      text-align: right;
      white-space: nowrap;
    }
    .narrow {
      width: 5rem;
    }
    .check {
      display: flex;
      gap: 0.4rem;
      align-items: center;
    }
  `,
})
export class WarehousesSection {
  private readonly api = inject(MagazzinoMagazziniService);

  protected readonly warehouses = signal<WarehouseResponse[]>([]);
  protected readonly editing = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected draft: WarehouseRequest = emptyDraft(1);
  protected created: WarehouseRequest = emptyDraft(1);

  constructor() {
    this.api.warehouseList().subscribe({
      next: (list) => {
        this.warehouses.set(list);
        this.created = emptyDraft(list.length + 1);
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected edit(w: WarehouseResponse): void {
    this.editing.set(w.id);
    this.draft = { ...w, address: w.address ?? undefined };
  }

  protected create(): void {
    this.start();
    this.api.warehouseCreate({ body: clean(this.created) }).subscribe({
      next: (w) => {
        this.busy.set(false);
        this.warehouses.update((list) => sorted([...list, w]));
        this.created = emptyDraft(this.warehouses().length + 1);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected save(w: WarehouseResponse): void {
    this.start();
    this.api.warehouseUpdate({ id: w.id, body: clean(this.draft) }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.editing.set(null);
        this.warehouses.update((list) =>
          sorted(list.map((x) => (x.id === updated.id ? updated : x))),
        );
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private start(): void {
    this.busy.set(true);
    this.error.set(null);
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}

function clean(w: WarehouseRequest): WarehouseRequest {
  return { ...w, name: w.name.trim(), address: w.address?.trim() || undefined };
}

function sorted(list: WarehouseResponse[]): WarehouseResponse[] {
  return [...list].sort((a, b) => a.priority - b.priority || a.name.localeCompare(b.name));
}
