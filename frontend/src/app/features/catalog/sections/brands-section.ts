import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BrandResponse } from '@core/api/generated/models';
import { CatalogoMarchiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Marchi dei produttori: i codici delle varianti sono univoci dentro ogni marchio. */
@Component({
  selector: 'app-brands-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Marchi</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <table class="table">
        <tbody>
          @for (b of brands(); track b.id) {
            <tr>
              <td>
                @if (editing() === b.id) {
                  <input
                    [attr.aria-label]="'Nome di ' + b.name"
                    maxlength="100"
                    [(ngModel)]="editName"
                  />
                } @else {
                  {{ b.name }}
                }
              </td>
              <td class="actions">
                @if (editing() === b.id) {
                  <button class="btn btn--small btn--primary" type="button" (click)="save(b)">
                    Salva
                  </button>
                  <button
                    class="btn btn--small btn--ghost"
                    type="button"
                    (click)="editing.set(null)"
                  >
                    Annulla
                  </button>
                } @else {
                  <button class="btn btn--small btn--ghost" type="button" (click)="edit(b)">
                    Rinomina
                  </button>
                  <button class="btn btn--small btn--danger" type="button" (click)="remove(b)">
                    Elimina
                  </button>
                }
              </td>
            </tr>
          } @empty {
            <tr>
              <td class="muted">Nessun marchio.</td>
            </tr>
          }
        </tbody>
      </table>
      <form class="row" (ngSubmit)="create()">
        <label class="field">
          Nuovo marchio
          <input name="brand" required maxlength="100" [(ngModel)]="name" />
        </label>
        <button class="btn btn--primary" type="submit" [disabled]="busy() || !name.trim()">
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
  `,
})
export class BrandsSection {
  private readonly api = inject(CatalogoMarchiService);

  protected readonly brands = signal<BrandResponse[]>([]);
  protected readonly editing = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected name = '';
  protected editName = '';

  constructor() {
    this.api.brandList().subscribe({
      next: (list) => this.brands.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected create(): void {
    this.start();
    this.api.brandCreate({ body: { name: this.name.trim() } }).subscribe({
      next: (created) => {
        this.busy.set(false);
        this.name = '';
        this.brands.update((list) => sortByName([...list, created]));
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected edit(brand: BrandResponse): void {
    this.editing.set(brand.id);
    this.editName = brand.name;
  }

  protected save(brand: BrandResponse): void {
    this.start();
    this.api.brandUpdate({ id: brand.id, body: { name: this.editName.trim() } }).subscribe({
      next: (updated) => {
        this.busy.set(false);
        this.editing.set(null);
        this.brands.update((list) =>
          sortByName(list.map((b) => (b.id === updated.id ? updated : b))),
        );
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected remove(brand: BrandResponse): void {
    this.start();
    this.api.brandDelete({ id: brand.id }).subscribe({
      next: () => {
        this.busy.set(false);
        this.brands.update((list) => list.filter((b) => b.id !== brand.id));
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

function sortByName(list: BrandResponse[]): BrandResponse[] {
  return [...list].sort((a, b) => a.name.localeCompare(b.name));
}
