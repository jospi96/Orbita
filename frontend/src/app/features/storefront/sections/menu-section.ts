import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  MenuNode,
  ProductCategoryResponse,
  ProductSummaryResponse,
  StorefrontResponse,
} from '@core/api/generated/models';
import {
  CatalogoCategorieService,
  CatalogoProdottiService,
  NegozioOnlineGestioneService,
} from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

type NodeType = MenuNode['type'];

/** Voce del menu in forma "piatta": la profondita' (0-2) dice se e' una sottovoce della precedente. */
interface Row {
  type: NodeType;
  targetId: string | null;
  url: string;
  labels: Record<string, string>;
  depth: number;
}

const MAX_DEPTH = 2;

function toRows(nodes: MenuNode[], depth = 0): Row[] {
  return nodes.flatMap((n) => [
    {
      type: n.type,
      targetId: n.targetId,
      url: n.url ?? '',
      labels: { ...n.labels },
      depth,
    },
    ...toRows(n.children, depth + 1),
  ]);
}

/** Ricostruisce l'albero: una riga con profondita' maggiore e' figlia della riga precedente. */
function toTree(rows: Row[]): MenuNode[] {
  const roots: MenuNode[] = [];
  const stack: MenuNode[] = [];
  for (const row of rows) {
    const node: MenuNode = {
      type: row.type,
      targetId: row.type === 'CATEGORY' || row.type === 'PRODUCT' ? row.targetId : null,
      url: row.type === 'LINK' ? row.url.trim() : null,
      labels: Object.fromEntries(Object.entries(row.labels).filter(([, label]) => label.trim())),
      children: [],
    };
    const depth = Math.min(row.depth, stack.length);
    stack.length = depth;
    (depth === 0 ? roots : stack[depth - 1].children).push(node);
    stack.push(node);
  }
  return roots;
}

/** Editor del menu dell'insegna: voci e sottovoci verso home, categorie, prodotti o link liberi. */
@Component({
  selector: 'app-menu-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <h2>Menu del negozio</h2>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <label class="field">
        Insegna
        <select name="storefront" [ngModel]="storefront()?.id" (ngModelChange)="select($event)">
          @for (s of storefronts(); track s.id) {
            <option [value]="s.id">{{ s.name }}</option>
          }
        </select>
      </label>
      @if (storefront(); as sf) {
        <p class="muted">
          Scrivi l'etichetta in ogni lingua del negozio ({{ sf.languages.join(', ') }}); quella
          predefinita ({{ sf.defaultLanguage }}) è obbligatoria. Fino a tre livelli.
        </p>
        @for (row of rows(); track $index; let i = $index) {
          <div class="item" [style.margin-left.rem]="row.depth * 2">
            <div class="row">
              <label class="field">
                Porta a
                <select [name]="'type' + i" [(ngModel)]="row.type">
                  <option value="HOME">Home</option>
                  <option value="CATEGORY">Categoria</option>
                  <option value="PRODUCT">Prodotto</option>
                  <option value="LINK">Link libero</option>
                </select>
              </label>
              @if (row.type === 'CATEGORY') {
                <label class="field">
                  Categoria
                  <select [name]="'cat' + i" [(ngModel)]="row.targetId">
                    <option [ngValue]="null">Scegli...</option>
                    @for (c of categories(); track c.id) {
                      <option [ngValue]="c.id">{{ c.path }}</option>
                    }
                  </select>
                </label>
              }
              @if (row.type === 'PRODUCT') {
                <label class="field">
                  Prodotto
                  <select [name]="'prod' + i" [(ngModel)]="row.targetId">
                    <option [ngValue]="null">Scegli...</option>
                    @for (p of products(); track p.id) {
                      <option [ngValue]="p.id">{{ p.title }}</option>
                    }
                  </select>
                </label>
              }
              @if (row.type === 'LINK') {
                <label class="field">
                  Indirizzo
                  <input
                    [name]="'url' + i"
                    placeholder="https://..."
                    maxlength="500"
                    [(ngModel)]="row.url"
                  />
                </label>
              }
              @for (l of sf.languages; track l) {
                <label class="field">
                  Etichetta {{ l.toUpperCase() }}
                  <input [name]="'label' + i + l" maxlength="100" [(ngModel)]="row.labels[l]" />
                </label>
              }
            </div>
            <div class="row">
              <button
                class="btn btn--small btn--ghost"
                type="button"
                [disabled]="i === 0"
                (click)="move(i, -1)"
              >
                Su
              </button>
              <button
                class="btn btn--small btn--ghost"
                type="button"
                [disabled]="i === rows().length - 1"
                (click)="move(i, 1)"
              >
                Giù
              </button>
              <button
                class="btn btn--small btn--ghost"
                type="button"
                [disabled]="row.depth === 0"
                (click)="indent(i, -1)"
              >
                ← Livello
              </button>
              <button
                class="btn btn--small btn--ghost"
                type="button"
                [disabled]="i === 0 || row.depth >= maxDepth || row.depth > rows()[i - 1].depth"
                (click)="indent(i, 1)"
              >
                Livello →
              </button>
              <button class="btn btn--small btn--danger" type="button" (click)="remove(i)">
                Togli
              </button>
            </div>
          </div>
        } @empty {
          <p class="muted">Menu vuoto: aggiungi la prima voce.</p>
        }
        <div class="row">
          <button class="btn btn--ghost" type="button" (click)="add(sf)">Aggiungi voce</button>
          <button class="btn btn--primary" type="button" [disabled]="busy()" (click)="save(sf)">
            Salva il menu
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    .item {
      border-left: 3px solid var(--color-primary);
      padding-left: 0.8rem;
      display: grid;
      gap: 0.4rem;
    }
  `,
})
export class MenuSection {
  private readonly api = inject(NegozioOnlineGestioneService);
  private readonly categoriesApi = inject(CatalogoCategorieService);
  private readonly productsApi = inject(CatalogoProdottiService);

  protected readonly maxDepth = MAX_DEPTH;
  protected readonly storefronts = signal<StorefrontResponse[]>([]);
  protected readonly storefront = signal<StorefrontResponse | null>(null);
  protected readonly rows = signal<Row[]>([]);
  protected readonly categories = signal<ProductCategoryResponse[]>([]);
  protected readonly products = signal<ProductSummaryResponse[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.categoriesApi.productCategoryList().subscribe({ next: (c) => this.categories.set(c) });
    this.productsApi
      .productSearch({ status: 'PUBLISHED', size: 100 })
      .subscribe({ next: (page) => this.products.set(page.items) });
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
    const sf = this.storefronts().find((s) => s.id === id) ?? null;
    this.storefront.set(sf);
    this.notice.set(null);
    if (sf) {
      this.api.shopAdminMenu({ id: sf.id }).subscribe({
        next: (menu) => this.rows.set(toRows(menu)),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
    }
  }

  protected add(sf: StorefrontResponse): void {
    this.rows.update((rows) => [
      ...rows,
      {
        type: 'CATEGORY',
        targetId: null,
        url: '',
        labels: Object.fromEntries(sf.languages.map((l) => [l, ''])),
        depth: 0,
      },
    ]);
  }

  protected remove(index: number): void {
    this.rows.update((rows) => rows.filter((_, i) => i !== index));
  }

  protected move(index: number, delta: number): void {
    this.rows.update((rows) => {
      const next = [...rows];
      [next[index], next[index + delta]] = [next[index + delta], next[index]];
      // La riga spostata non puo' stare piu' in profondita' di quanto permetta la precedente.
      return next.map((r, i) => ({
        ...r,
        depth: i === 0 ? 0 : Math.min(r.depth, next[i - 1].depth + 1),
      }));
    });
  }

  protected indent(index: number, delta: number): void {
    this.rows.update((rows) =>
      rows.map((r, i) => (i === index ? { ...r, depth: r.depth + delta } : r)),
    );
  }

  protected save(sf: StorefrontResponse): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    this.api.shopAdminReplaceMenu({ id: sf.id, body: toTree(this.rows()) }).subscribe({
      next: (menu) => {
        this.busy.set(false);
        this.rows.set(toRows(menu));
        this.notice.set('Menu salvato.');
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
