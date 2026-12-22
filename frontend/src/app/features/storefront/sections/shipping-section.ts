import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ShippingRateDto, ShippingZoneResponse } from '@core/api/generated/models';
import { NegozioOnlineOrdiniESpedizioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { formatMoney } from '@shared/util/format';

interface ZoneDraft {
  id: string | null;
  name: string;
  position: number;
  allOtherCountries: boolean;
  active: boolean;
  countries: string;
  rates: ShippingRateDto[];
}

const BASIS_LABELS: Record<ShippingRateDto['basis'], string> = {
  FLAT: 'Prezzo fisso',
  WEIGHT: 'Per peso (grammi)',
  AMOUNT: 'Per importo (euro)',
};

const newRate = (position: number): ShippingRateDto => ({
  id: null,
  name: '',
  basis: 'FLAT',
  minValue: null,
  maxValue: null,
  price: 0,
  freeAbove: null,
  position,
  active: true,
});

/**
 * Zone di spedizione (gruppi di paesi) con le loro tariffe: prezzo fisso, per peso o per importo,
 * con soglia di spedizione gratuita. Importi in euro IVA inclusa.
 */
@Component({
  selector: 'app-shipping-section',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack">
      <div class="page-header">
        <h2>Spedizioni</h2>
        <button class="btn btn--primary" type="button" (click)="create()">Nuova zona</button>
      </div>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      <table class="table">
        <tbody>
          @for (z of zones(); track z.id) {
            <tr>
              <td>
                <strong>{{ z.name }}</strong>
                @if (!z.active) {
                  <span class="badge">Disattiva</span>
                }
                <div class="muted">
                  {{ z.allOtherCountries ? 'Tutti gli altri paesi' : z.countries.join(', ') }}
                </div>
                <div>
                  @for (r of z.rates; track r.id) {
                    <span class="badge">{{ r.name }}: {{ money(r.price) }}</span>
                  }
                </div>
              </td>
              <td class="actions">
                <button class="btn btn--small btn--ghost" type="button" (click)="edit(z)">
                  Modifica
                </button>
                <button class="btn btn--small btn--ghost" type="button" (click)="remove(z)">
                  Elimina
                </button>
              </td>
            </tr>
          } @empty {
            <tr>
              <td>Nessuna zona: senza zone il negozio non può spedire, solo il ritiro in sede.</td>
            </tr>
          }
        </tbody>
      </table>
    </div>

    @if (draft(); as d) {
      <form class="card stack" (ngSubmit)="save(d)">
        <h2>{{ d.id ? 'Modifica zona' : 'Nuova zona' }}</h2>
        <div class="row">
          <label class="field">Nome <input name="name" required [(ngModel)]="d.name" /></label>
          <label class="field"
            >Ordine <input name="position" type="number" [(ngModel)]="d.position"
          /></label>
        </div>
        <label class="choice">
          <input type="checkbox" name="other" [(ngModel)]="d.allOtherCountries" />
          Vale per tutti i paesi non elencati in altre zone
        </label>
        @if (!d.allOtherCountries) {
          <label class="field">
            Paesi (codici a due lettere separati da virgola, es. IT, SM, VA)
            <input name="countries" [(ngModel)]="d.countries" />
          </label>
        }
        <label class="choice">
          <input type="checkbox" name="active" [(ngModel)]="d.active" /> Attiva
        </label>
        <h3>Tariffe</h3>
        @for (r of d.rates; track $index; let i = $index) {
          <fieldset class="rate">
            <div class="row">
              <label class="field"
                >Nome <input [name]="'rn' + i" required [(ngModel)]="r.name"
              /></label>
              <label class="field">
                Calcolo
                <select [name]="'rb' + i" [(ngModel)]="r.basis">
                  @for (b of bases; track b) {
                    <option [value]="b">{{ basisLabel(b) }}</option>
                  }
                </select>
              </label>
              <label class="field"
                >Prezzo €
                <input [name]="'rp' + i" type="number" min="0" step="0.01" [(ngModel)]="r.price"
              /></label>
            </div>
            <div class="row">
              @if (r.basis !== 'FLAT') {
                <label class="field"
                  >Da (compreso)
                  <input [name]="'rmin' + i" type="number" min="0" [(ngModel)]="r.minValue"
                /></label>
                <label class="field"
                  >A (escluso)
                  <input [name]="'rmax' + i" type="number" min="0" [(ngModel)]="r.maxValue"
                /></label>
              }
              <label class="field"
                >Gratis sopra € (facoltativo)
                <input
                  [name]="'rf' + i"
                  type="number"
                  min="0"
                  step="0.01"
                  [(ngModel)]="r.freeAbove"
              /></label>
              <label class="choice">
                <input type="checkbox" [name]="'ra' + i" [(ngModel)]="r.active" /> Attiva
              </label>
              <button class="btn btn--small btn--ghost" type="button" (click)="removeRate(d, i)">
                Togli
              </button>
            </div>
          </fieldset>
        }
        <button class="btn btn--ghost" type="button" (click)="addRate(d)">Aggiungi tariffa</button>
        <div class="actions">
          <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
          <button class="btn btn--ghost" type="button" (click)="draft.set(null)">Annulla</button>
        </div>
      </form>
    }
  `,
  styles: `
    .row {
      display: flex;
      gap: 0.8rem;
      flex-wrap: wrap;
      align-items: end;
    }
    .choice {
      display: flex;
      gap: 0.5rem;
      align-items: center;
    }
    .rate {
      border: 1px solid color-mix(in srgb, var(--color-text) 15%, transparent);
      border-radius: var(--radius);
      padding: 0.6rem;
    }
    .card + .card {
      margin-top: 1rem;
    }
  `,
})
export class ShippingSection implements OnInit {
  protected readonly money = formatMoney;
  private readonly api = inject(NegozioOnlineOrdiniESpedizioniService);

  protected readonly zones = signal<ShippingZoneResponse[]>([]);
  protected readonly draft = signal<ZoneDraft | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly bases = Object.keys(BASIS_LABELS) as ShippingRateDto['basis'][];

  ngOnInit(): void {
    this.load();
  }

  protected basisLabel(basis: ShippingRateDto['basis']): string {
    return BASIS_LABELS[basis];
  }

  protected create(): void {
    this.draft.set({
      id: null,
      name: '',
      position: this.zones().length + 1,
      allOtherCountries: false,
      active: true,
      countries: 'IT',
      rates: [{ ...newRate(1), name: 'Standard' }],
    });
  }

  protected edit(zone: ShippingZoneResponse): void {
    this.draft.set({
      id: zone.id,
      name: zone.name,
      position: zone.position,
      allOtherCountries: zone.allOtherCountries,
      active: zone.active,
      countries: zone.countries.join(', '),
      rates: zone.rates.map((r) => ({ ...r })),
    });
  }

  protected addRate(draft: ZoneDraft): void {
    draft.rates = [...draft.rates, newRate(draft.rates.length + 1)];
    this.draft.set({ ...draft });
  }

  protected removeRate(draft: ZoneDraft, index: number): void {
    draft.rates = draft.rates.filter((_, i) => i !== index);
    this.draft.set({ ...draft });
  }

  protected save(draft: ZoneDraft): void {
    const body = {
      name: draft.name,
      position: draft.position,
      allOtherCountries: draft.allOtherCountries,
      active: draft.active,
      countries: draft.allOtherCountries
        ? []
        : draft.countries
            .split(',')
            .map((c) => c.trim().toUpperCase())
            .filter((c) => c.length > 0),
      rates: draft.rates.map((r, i) => ({
        ...r,
        position: i + 1,
        minValue: r.basis === 'FLAT' ? null : emptyToNull(r.minValue),
        maxValue: r.basis === 'FLAT' ? null : emptyToNull(r.maxValue),
        freeAbove: emptyToNull(r.freeAbove),
      })),
    };
    this.busy.set(true);
    this.error.set(null);
    const request = draft.id
      ? this.api.shopOrderAdminUpdateZone({ id: draft.id, body })
      : this.api.shopOrderAdminCreateZone({ body });
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.draft.set(null);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  protected remove(zone: ShippingZoneResponse): void {
    this.api.shopOrderAdminDeleteZone({ id: zone.id }).subscribe({
      next: () => this.load(),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private load(): void {
    this.api.shopOrderAdminZones().subscribe({
      next: (zones) => this.zones.set(zones),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}

function emptyToNull(value: number | null | string): number | null {
  return value === null || value === '' ? null : Number(value);
}
