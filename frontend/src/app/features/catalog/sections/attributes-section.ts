import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ProductAttributeResponse } from '@core/api/generated/models';
import { CatalogoAttributiService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Attributi personalizzati (Taglia, Colore, Materiale...) da cui nascono le varianti. */
@Component({
  selector: 'app-attributes-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <div class="grid-2">
        @for (a of attributes(); track a.id) {
          <div class="card stack">
            <div class="row between">
              <h2>{{ a.name }}</h2>
              <button class="btn btn--small btn--danger" type="button" (click)="removeAttribute(a)">
                Elimina
              </button>
            </div>
            <div class="chips">
              @for (v of a.values; track v.id) {
                <span class="badge">
                  {{ v.value }}
                  <button
                    type="button"
                    class="chip-remove"
                    [attr.aria-label]="'Elimina ' + v.value"
                    (click)="removeValue(a, v.id)"
                  >
                    ×
                  </button>
                </span>
              } @empty {
                <span class="muted">Nessun valore.</span>
              }
            </div>
            <form class="row" (ngSubmit)="addValue(a)">
              <label class="field">
                Nuovo valore
                <input
                  [name]="'value-' + a.id"
                  maxlength="100"
                  [ngModel]="drafts()[a.id] ?? ''"
                  (ngModelChange)="setDraft(a.id, $event)"
                />
              </label>
              <button
                class="btn btn--primary"
                type="submit"
                [disabled]="busy() || !(drafts()[a.id] ?? '').trim()"
              >
                Aggiungi
              </button>
            </form>
          </div>
        } @empty {
          <p class="muted">Nessun attributo: creane uno, per esempio Taglia o Colore.</p>
        }
      </div>
      <form class="card row" (ngSubmit)="createAttribute()">
        <label class="field">
          Nuovo attributo
          <input name="attribute" required maxlength="100" [(ngModel)]="name" />
        </label>
        <button class="btn btn--primary" type="submit" [disabled]="busy() || !name.trim()">
          Crea attributo
        </button>
      </form>
    </div>
  `,
  styles: `
    .between {
      justify-content: space-between;
    }
    .chips {
      display: flex;
      flex-wrap: wrap;
      gap: 0.4rem;
    }
    .chip-remove {
      border: 0;
      background: none;
      cursor: pointer;
      padding: 0 0 0 0.25rem;
      color: inherit;
    }
  `,
})
export class AttributesSection {
  private readonly api = inject(CatalogoAttributiService);

  protected readonly attributes = signal<ProductAttributeResponse[]>([]);
  protected readonly drafts = signal<Record<string, string>>({});
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected name = '';

  constructor() {
    this.reload();
  }

  protected setDraft(attributeId: string, value: string): void {
    this.drafts.update((d) => ({ ...d, [attributeId]: value }));
  }

  protected createAttribute(): void {
    this.start();
    const body = { name: this.name.trim(), sortOrder: this.attributes().length + 1 };
    this.api.productAttributeCreate({ body }).subscribe({
      next: (created) => {
        this.busy.set(false);
        this.name = '';
        this.attributes.update((list) => [...list, created]);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected removeAttribute(attribute: ProductAttributeResponse): void {
    this.start();
    this.api.productAttributeDelete({ id: attribute.id }).subscribe({
      next: () => {
        this.busy.set(false);
        this.attributes.update((list) => list.filter((a) => a.id !== attribute.id));
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected addValue(attribute: ProductAttributeResponse): void {
    this.start();
    const body = {
      value: (this.drafts()[attribute.id] ?? '').trim(),
      sortOrder: attribute.values.length + 1,
    };
    this.api.productAttributeAddValue({ id: attribute.id, body }).subscribe({
      next: (created) => {
        this.busy.set(false);
        this.setDraft(attribute.id, '');
        this.attributes.update((list) =>
          list.map((a) => (a.id === attribute.id ? { ...a, values: [...a.values, created] } : a)),
        );
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected removeValue(attribute: ProductAttributeResponse, valueId: string): void {
    this.start();
    this.api.productAttributeDeleteValue({ id: attribute.id, valueId }).subscribe({
      next: () => {
        this.busy.set(false);
        this.attributes.update((list) =>
          list.map((a) =>
            a.id === attribute.id ? { ...a, values: a.values.filter((v) => v.id !== valueId) } : a,
          ),
        );
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private reload(): void {
    this.api.productAttributeList().subscribe({
      next: (list) => this.attributes.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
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
