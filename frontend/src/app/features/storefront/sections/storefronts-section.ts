import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { StorefrontRequest, StorefrontResponse } from '@core/api/generated/models';
import { CatalogoLingueService, NegozioOnlineGestioneService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

interface Draft {
  name: string;
  active: boolean;
  basePath: string;
  defaultLanguage: string;
  languages: Set<string>;
  defaultCurrency: string;
  currencies: Set<string>;
  companyName: string;
  vatId: string;
  address: string;
  email: string;
  phone: string;
  footerText: string;
}

function emptyDraft(language: string): Draft {
  return {
    name: '',
    active: true,
    basePath: 'shop',
    defaultLanguage: language,
    languages: new Set([language]),
    defaultCurrency: 'EUR',
    currencies: new Set(['EUR']),
    companyName: '',
    vatId: '',
    address: '',
    email: '',
    phone: '',
    footerText: '',
  };
}

/**
 * Insegne dell'azienda: ognuna ha i suoi domini, le sue lingue e valute e i dati mostrati nel
 * footer. Un dominio porta sempre alla stessa insegna.
 */
@Component({
  selector: 'app-storefronts-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="card stack">
        <h2>Insegne</h2>
        <table class="table">
          <tbody>
            @for (s of storefronts(); track s.id) {
              <tr>
                <td>
                  <strong>{{ s.name }}</strong>
                  @if (!s.active) {
                    <span class="badge">Non attiva</span>
                  }
                  <div class="muted">{{ s.domains.join(', ') || 'Nessun dominio collegato' }}</div>
                </td>
                <td class="actions">
                  <button class="btn btn--small btn--ghost" type="button" (click)="edit(s)">
                    Modifica
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td class="muted">Nessuna insegna: creane una per aprire il negozio.</td>
              </tr>
            }
          </tbody>
        </table>
        <div>
          <button class="btn btn--primary" type="button" (click)="create()">Nuova insegna</button>
        </div>
      </div>

      @if (editing(); as current) {
        <form class="card stack" (ngSubmit)="save()">
          <h2>{{ current === 'new' ? 'Nuova insegna' : 'Insegna ' + draft.name }}</h2>
          <div class="row">
            <label class="field">
              Nome
              <input name="name" required maxlength="100" [(ngModel)]="draft.name" />
            </label>
            <label class="field">
              Percorso del negozio
              <input name="basePath" required maxlength="50" [(ngModel)]="draft.basePath" />
            </label>
            <label class="check">
              <input type="checkbox" name="active" [(ngModel)]="draft.active" />
              Insegna attiva
            </label>
          </div>

          <fieldset>
            <legend>Lingue (tra quelle attive nel catalogo)</legend>
            <div class="row">
              @for (l of languageChoices(); track l) {
                <label class="check">
                  <input
                    type="checkbox"
                    [name]="'lang-' + l"
                    [checked]="draft.languages.has(l)"
                    (change)="toggle(draft.languages, l)"
                  />
                  {{ l.toUpperCase() }}
                </label>
              }
              <label class="field">
                Predefinita
                <select name="defaultLanguage" [(ngModel)]="draft.defaultLanguage">
                  @for (l of languageChoices(); track l) {
                    <option [value]="l">{{ l.toUpperCase() }}</option>
                  }
                </select>
              </label>
            </div>
          </fieldset>

          <fieldset>
            <legend>Valute (cambio del giorno dall'euro)</legend>
            <div class="row">
              @for (c of currencyChoices(); track c) {
                <label class="check">
                  <input
                    type="checkbox"
                    [name]="'cur-' + c"
                    [checked]="draft.currencies.has(c)"
                    (change)="toggle(draft.currencies, c)"
                  />
                  {{ c }}
                </label>
              }
              <label class="field">
                Predefinita
                <select name="defaultCurrency" [(ngModel)]="draft.defaultCurrency">
                  @for (c of currencyChoices(); track c) {
                    <option [value]="c">{{ c }}</option>
                  }
                </select>
              </label>
            </div>
          </fieldset>

          <fieldset>
            <legend>Dati aziendali nel footer</legend>
            <div class="row">
              <label class="field">
                Ragione sociale
                <input name="companyName" maxlength="200" [(ngModel)]="draft.companyName" />
              </label>
              <label class="field">
                Partita IVA
                <input name="vatId" maxlength="30" [(ngModel)]="draft.vatId" />
              </label>
            </div>
            <label class="field">
              Indirizzo
              <input name="address" maxlength="300" [(ngModel)]="draft.address" />
            </label>
            <div class="row">
              <label class="field">
                Email
                <input name="email" type="email" maxlength="200" [(ngModel)]="draft.email" />
              </label>
              <label class="field">
                Telefono
                <input name="phone" maxlength="50" [(ngModel)]="draft.phone" />
              </label>
            </div>
            <label class="field">
              Testo libero
              <textarea
                name="footerText"
                rows="2"
                maxlength="1000"
                [(ngModel)]="draft.footerText"
              ></textarea>
            </label>
          </fieldset>

          <div class="row">
            <button
              class="btn btn--primary"
              type="submit"
              [disabled]="busy() || !draft.name.trim()"
            >
              Salva
            </button>
            <button class="btn btn--ghost" type="button" (click)="editing.set(null)">Chiudi</button>
          </div>
        </form>

        @if (current !== 'new') {
          <div class="card stack">
            <h2>Immagine della home</h2>
            <p class="muted">
              Compare nella home del negozio al posto del nome dell'insegna, ad esempio il logo
              grande o un'insegna disegnata. PNG, JPEG o WebP.
            </p>
            @if (heroImageUrl(); as url) {
              <img class="hero-preview" [src]="url" alt="Immagine della home" />
            } @else {
              <p class="muted">Nessuna immagine: la home mostra il nome "{{ draft.name }}".</p>
            }
            <div class="row">
              <label class="btn btn--ghost upload">
                {{ heroImageUrl() ? 'Sostituisci immagine' : 'Carica immagine' }}
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  [disabled]="busy()"
                  (change)="uploadHero($event)"
                />
              </label>
              @if (heroImageUrl()) {
                <button
                  class="btn btn--danger"
                  type="button"
                  [disabled]="busy()"
                  (click)="removeHero()"
                >
                  Togli immagine
                </button>
              }
            </div>
          </div>

          <div class="card stack">
            <h2>Domini</h2>
            <p class="muted">
              Chi apre uno di questi indirizzi vede questa insegna. Con una sola azienda installata
              il negozio si apre anche da un indirizzo non collegato.
            </p>
            <ul>
              @for (d of domains(); track d) {
                <li>
                  {{ d }}
                  <button
                    class="btn btn--small btn--danger"
                    type="button"
                    (click)="removeDomain(d)"
                  >
                    Scollega
                  </button>
                </li>
              }
            </ul>
            <form class="row" (ngSubmit)="addDomain()">
              <label class="field">
                Nuovo dominio
                <input
                  name="domain"
                  placeholder="negozio.it"
                  maxlength="253"
                  [(ngModel)]="newDomain"
                />
              </label>
              <button
                class="btn btn--primary"
                type="submit"
                [disabled]="busy() || !newDomain.trim()"
              >
                Collega
              </button>
            </form>
          </div>
        }
      }
    </div>
  `,
  styles: `
    .actions {
      text-align: right;
    }
    .hero-preview {
      max-width: 20rem;
      max-height: 8rem;
      object-fit: contain;
      align-self: flex-start;
    }
    .upload input {
      display: none;
    }
  `,
})
export class StorefrontsSection {
  private readonly api = inject(NegozioOnlineGestioneService);
  private readonly settings = inject(CatalogoLingueService);

  protected readonly storefronts = signal<StorefrontResponse[]>([]);
  protected readonly editing = signal<string | 'new' | null>(null);
  protected readonly domains = signal<string[]>([]);
  protected readonly heroImageUrl = signal<string | null>(null);
  protected readonly languageChoices = signal<string[]>(['it']);
  protected readonly currencyChoices = signal<string[]>(['EUR']);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected draft: Draft = emptyDraft('it');
  protected newDomain = '';

  constructor() {
    this.reload();
    this.settings.catalogSettingsGet().subscribe({
      next: (s) => this.languageChoices.set(s.languages),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    this.api.shopAdminExchangeRates().subscribe({
      next: (rates) => this.currencyChoices.set(['EUR', ...rates.map((r) => r.currency)]),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected create(): void {
    this.draft = emptyDraft(this.languageChoices()[0] ?? 'it');
    this.domains.set([]);
    this.heroImageUrl.set(null);
    this.editing.set('new');
    this.notice.set(null);
  }

  protected edit(s: StorefrontResponse): void {
    this.draft = {
      name: s.name,
      active: s.active,
      basePath: s.basePath,
      defaultLanguage: s.defaultLanguage,
      languages: new Set(s.languages),
      defaultCurrency: s.defaultCurrency,
      currencies: new Set(s.currencies),
      companyName: s.companyName ?? '',
      vatId: s.vatId ?? '',
      address: s.address ?? '',
      email: s.email ?? '',
      phone: s.phone ?? '',
      footerText: s.footerText ?? '',
    };
    this.domains.set(s.domains);
    this.heroImageUrl.set(s.heroImageUrl ?? null);
    this.editing.set(s.id);
    this.notice.set(null);
  }

  protected toggle(set: Set<string>, value: string): void {
    if (!set.delete(value)) {
      set.add(value);
    }
  }

  protected save(): void {
    const d = this.draft;
    const body: StorefrontRequest = {
      name: d.name.trim(),
      active: d.active,
      basePath: d.basePath.trim(),
      defaultLanguage: d.defaultLanguage,
      languages: [...d.languages],
      defaultCurrency: d.defaultCurrency,
      currencies: [...d.currencies],
      companyName: d.companyName.trim() || undefined,
      vatId: d.vatId.trim() || undefined,
      address: d.address.trim() || undefined,
      email: d.email.trim() || undefined,
      phone: d.phone.trim() || undefined,
      footerText: d.footerText.trim() || undefined,
    };
    const id = this.editing();
    const call =
      id && id !== 'new'
        ? this.api.shopAdminUpdate({ id, body })
        : this.api.shopAdminCreate({ body });
    this.run(call, (saved) => {
      this.notice.set('Insegna salvata.');
      this.editing.set(saved.id);
      this.domains.set(saved.domains);
    });
  }

  protected addDomain(): void {
    const id = this.editing();
    if (!id || id === 'new') {
      return;
    }
    this.run(this.api.shopAdminAddDomain({ id, body: { domain: this.newDomain.trim() } }), (s) => {
      this.newDomain = '';
      this.domains.set(s.domains);
    });
  }

  protected removeDomain(domain: string): void {
    const id = this.editing();
    if (!id || id === 'new') {
      return;
    }
    this.run(this.api.shopAdminRemoveDomain({ id, domain }), (s) => this.domains.set(s.domains));
  }

  protected uploadHero(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    const id = this.editing();
    if (!file || !id || id === 'new') {
      return;
    }
    this.run(this.api.shopAdminUploadHeroImage({ id, body: { file } }), (s) => {
      input.value = '';
      this.heroImageUrl.set(s.heroImageUrl ?? null);
      this.notice.set('Immagine della home salvata.');
    });
  }

  protected removeHero(): void {
    const id = this.editing();
    if (!id || id === 'new') {
      return;
    }
    this.run(this.api.shopAdminRemoveHeroImage({ id }), (s) =>
      this.heroImageUrl.set(s.heroImageUrl ?? null),
    );
  }

  private run(
    call: import('rxjs').Observable<StorefrontResponse>,
    done: (saved: StorefrontResponse) => void,
  ): void {
    this.busy.set(true);
    this.error.set(null);
    call.subscribe({
      next: (saved) => {
        this.busy.set(false);
        done(saved);
        this.reload();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private reload(): void {
    this.api.shopAdminList().subscribe({
      next: (list) => this.storefronts.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
