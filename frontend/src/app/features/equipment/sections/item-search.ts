import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LoanStock } from '@core/api/generated/models';
import { PersonaleDotazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { freeLabel } from '@shared/util/equipment-labels';

/** Cerca un articolo fisico del catalogo e lo propone a chi la usa. */
@Component({
  selector: 'app-item-search',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      <div class="row">
        <label class="field grow">
          Cerca nel catalogo per nome o codice
          <input
            type="search"
            [ngModel]="query()"
            (ngModelChange)="query.set($event)"
            [ngModelOptions]="{ standalone: true }"
            (keydown.enter)="$event.preventDefault(); search()"
          />
        </label>
        <button class="btn" type="button" (click)="search()">Cerca</button>
      </div>
      @if (error(); as message) {
        <p class="muted" role="alert">{{ message }}</p>
      }
      @if (found(); as items) {
        <ul>
          @for (item of items; track item.variantId) {
            <li>
              <span>
                {{ item.name }}
                <span class="muted">{{ item.code }}{{ free(item) ? ', ' + free(item) : '' }}</span>
              </span>
              <button class="btn btn--small" type="button" (click)="pick(item)">Scegli</button>
            </li>
          } @empty {
            <li class="muted">Nessun articolo trovato. Si aggiungono dal Catalogo.</li>
          }
        </ul>
      }
    </div>
  `,
  styles: `
    .row {
      align-items: flex-end;
    }
    .grow {
      flex: 1;
    }
    ul {
      margin: 0;
      padding: 0;
      list-style: none;
      max-height: 16rem;
      overflow-y: auto;
    }
    li {
      display: flex;
      gap: 0.75rem;
      align-items: center;
      justify-content: space-between;
      padding: 0.375rem 0;
    }
  `,
})
export class ItemSearch {
  private readonly api = inject(PersonaleDotazioniService);

  readonly picked = output<LoanStock>();

  protected readonly free = freeLabel;
  protected readonly query = signal('');
  protected readonly found = signal<LoanStock[] | null>(null);
  protected readonly error = signal<string | null>(null);

  protected search(): void {
    this.error.set(null);
    this.api.equipmentSearchItems({ query: this.query().trim() || undefined }).subscribe({
      next: (items) => this.found.set(items),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected pick(item: LoanStock): void {
    this.found.set(null);
    this.query.set('');
    this.picked.emit(item);
  }
}
