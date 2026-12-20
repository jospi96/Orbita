import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { StorefrontResponse, TestimonialResponse } from '@core/api/generated/models';
import { NegozioOnlineGestioneService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

interface Draft {
  author: string;
  role: string;
  body: string;
  rating: number | null;
  language: string;
  active: boolean;
}

const EMPTY: Draft = { author: '', role: '', body: '', rating: 5, language: '', active: true };

/** Sezione "Dicono di noi": le opinioni dei clienti mostrate nella home del negozio. */
@Component({
  selector: 'app-testimonials-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Dicono di noi</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <label class="field">
        Insegna
        <select name="storefront" [ngModel]="storefront()?.id" (ngModelChange)="select($event)">
          @for (s of storefronts(); track s.id) {
            <option [value]="s.id">{{ s.name }}</option>
          }
        </select>
      </label>
      <table class="table">
        <tbody>
          @for (t of items(); track t.id; let i = $index) {
            <tr>
              <td>
                <strong>{{ t.author }}</strong>
                @if (t.role) {
                  , {{ t.role }}
                }
                @if (t.rating) {
                  <span aria-label="valutazione">{{ '★'.repeat(t.rating) }}</span>
                }
                @if (!t.active) {
                  <span class="badge">Nascosta</span>
                }
                @if (t.language) {
                  <span class="badge">{{ t.language.toUpperCase() }}</span>
                }
                <div>{{ t.body }}</div>
              </td>
              <td class="actions">
                <button class="btn btn--small btn--ghost" type="button" (click)="edit(t)">
                  Modifica
                </button>
                <button class="btn btn--small btn--danger" type="button" (click)="remove(t)">
                  Elimina
                </button>
              </td>
            </tr>
          } @empty {
            <tr>
              <td class="muted">Nessuna opinione.</td>
            </tr>
          }
        </tbody>
      </table>
      <form class="stack" (ngSubmit)="save()">
        <h3>{{ editing() ? 'Modifica opinione' : 'Nuova opinione' }}</h3>
        <div class="row">
          <label class="field">
            Autore
            <input name="author" required maxlength="100" [(ngModel)]="draft.author" />
          </label>
          <label class="field">
            Ruolo (facoltativo)
            <input name="role" maxlength="100" [(ngModel)]="draft.role" />
          </label>
          <label class="field">
            Stelle
            <select name="rating" [(ngModel)]="draft.rating">
              <option [ngValue]="null">Nessuna</option>
              @for (n of [5, 4, 3, 2, 1]; track n) {
                <option [ngValue]="n">{{ n }}</option>
              }
            </select>
          </label>
          <label class="field">
            Lingua
            <select name="language" [(ngModel)]="draft.language">
              <option value="">Tutte</option>
              @for (l of storefront()?.languages ?? []; track l) {
                <option [value]="l">{{ l.toUpperCase() }}</option>
              }
            </select>
          </label>
          <label class="check">
            <input type="checkbox" name="active" [(ngModel)]="draft.active" />
            Visibile
          </label>
        </div>
        <label class="field">
          Testo
          <textarea
            name="body"
            rows="3"
            required
            maxlength="2000"
            [(ngModel)]="draft.body"
          ></textarea>
        </label>
        <div class="row">
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="busy() || !draft.author.trim() || !draft.body.trim() || !storefront()"
          >
            Salva
          </button>
          @if (editing()) {
            <button class="btn btn--ghost" type="button" (click)="reset()">Annulla</button>
          }
        </div>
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
export class TestimonialsSection {
  private readonly api = inject(NegozioOnlineGestioneService);

  protected readonly storefronts = signal<StorefrontResponse[]>([]);
  protected readonly storefront = signal<StorefrontResponse | null>(null);
  protected readonly items = signal<TestimonialResponse[]>([]);
  protected readonly editing = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected draft: Draft = { ...EMPTY };

  constructor() {
    this.api.shopAdminList().subscribe({
      next: (list) => {
        this.storefronts.set(list);
        if (list.length) {
          this.select(list[0].id);
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected select(id: string): void {
    this.storefront.set(this.storefronts().find((s) => s.id === id) ?? null);
    this.reset();
    this.load();
  }

  protected edit(t: TestimonialResponse): void {
    this.editing.set(t.id);
    this.draft = {
      author: t.author,
      role: t.role ?? '',
      body: t.body,
      rating: t.rating ?? null,
      language: t.language ?? '',
      active: t.active,
    };
  }

  protected reset(): void {
    this.editing.set(null);
    this.draft = { ...EMPTY };
  }

  protected save(): void {
    const storefront = this.storefront();
    if (!storefront) {
      return;
    }
    const d = this.draft;
    const body = {
      author: d.author.trim(),
      role: d.role.trim() || undefined,
      body: d.body.trim(),
      rating: d.rating ?? undefined,
      language: d.language || undefined,
      position: this.items().length + 1,
      active: d.active,
    };
    const id = this.editing();
    const call = id
      ? this.api.shopAdminUpdateTestimonial({ id, body })
      : this.api.shopAdminCreateTestimonial({ id: storefront.id, body });
    this.busy.set(true);
    this.error.set(null);
    call.subscribe({
      next: () => {
        this.busy.set(false);
        this.reset();
        this.load();
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected remove(t: TestimonialResponse): void {
    this.api.shopAdminDeleteTestimonial({ id: t.id }).subscribe({
      next: () => this.load(),
      error: (e: unknown) => this.fail(e),
    });
  }

  private load(): void {
    const storefront = this.storefront();
    if (!storefront) {
      this.items.set([]);
      return;
    }
    this.api.shopAdminTestimonials({ id: storefront.id }).subscribe({
      next: (list) => this.items.set(list),
      error: (e: unknown) => this.fail(e),
    });
  }

  private fail(error: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(error));
  }
}
