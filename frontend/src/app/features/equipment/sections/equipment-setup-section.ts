import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { EquipmentSettingsDto, LoanStock } from '@core/api/generated/models';
import { PersonaleDotazioniService } from '@core/api/generated/services';
import { AuthSession } from '@core/auth/auth-session';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { freeLabel } from '@shared/util/equipment-labels';
import { formatMoney } from '@shared/util/format';
import { ItemSearch } from './item-search';

/** Articoli che le persone possono chiedere, limite di spesa e preavviso dei rinnovi. */
@Component({
  selector: 'app-equipment-setup-section',
  imports: [FormsModule, Alert, ItemSearch],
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
        <h2>Articoli che si possono chiedere</h2>
        <p class="muted">
          Compaiono nell’area personale insieme alle licenze. Il resto del catalogo non si vede.
        </p>
        <ul>
          @for (item of catalog(); track item.variantId) {
            <li>
              <span>
                {{ item.name }}
                <span class="muted">
                  {{ item.code }}{{ free(item) ? ', ' + free(item) : ''
                  }}{{ item.cost === null ? '' : ', circa ' + money(item.cost) }}
                </span>
              </span>
              <button
                class="btn btn--ghost btn--small"
                type="button"
                [disabled]="busy()"
                (click)="remove(item)"
              >
                Togli
              </button>
            </li>
          } @empty {
            <li class="muted">
              Nessun articolo: per ora le persone possono fare solo richieste libere.
            </li>
          }
        </ul>
        <app-item-search (picked)="add($event)" />
      </div>
      @if (settings(); as s) {
        <form class="card stack" #f="ngForm" (ngSubmit)="save(s)">
          <h2>Regole</h2>
          <div class="grid-2">
            <label class="field">
              Serve anche l’amministratore sopra, in euro
              <input
                name="approvalLimit"
                type="number"
                min="0"
                step="0.01"
                [disabled]="!canChange"
                [(ngModel)]="s.approvalLimit"
              />
              <small>
                Vale per l’hardware e le richieste libere. Vuoto: basta sempre il responsabile.
              </small>
            </label>
            <label class="field">
              Segnala i rinnovi delle licenze da giorni prima
              <input
                name="renewalNoticeDays"
                type="number"
                min="0"
                max="365"
                required
                [disabled]="!canChange"
                [(ngModel)]="s.renewalNoticeDays"
              />
            </label>
          </div>
          @if (canChange) {
            <div class="row">
              <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
                Salva
              </button>
            </div>
          } @else {
            <p class="muted">Le cambia solo chi dà il secondo via libera alle spese.</p>
          }
        </form>
      }
    </div>
  `,
  styles: `
    h2,
    .card p {
      margin: 0;
    }
    ul {
      margin: 0;
      padding: 0;
      list-style: none;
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
export class EquipmentSetupSection {
  private readonly api = inject(PersonaleDotazioniService);

  protected readonly canChange = inject(AuthSession).can('EQUIPMENT_AUTHORIZE');
  protected readonly free = freeLabel;
  protected readonly money = formatMoney;
  protected readonly catalog = signal<LoanStock[]>([]);
  protected readonly settings = signal<EquipmentSettingsDto | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.api.equipmentCatalog().subscribe({
      next: (items) => this.catalog.set(items),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    this.api.equipmentSettings().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected add(item: LoanStock): void {
    const ids = this.catalog().map((i) => i.variantId);
    if (!ids.includes(item.variantId)) {
      this.saveCatalog([...ids, item.variantId], `${item.name} ora si può chiedere.`);
    }
  }

  protected remove(item: LoanStock): void {
    this.saveCatalog(
      this.catalog()
        .map((i) => i.variantId)
        .filter((id) => id !== item.variantId),
      `${item.name} non si può più chiedere.`,
    );
  }

  private saveCatalog(variantIds: string[], message: string): void {
    this.start();
    this.api.equipmentUpdateCatalog({ body: { variantIds } }).subscribe({
      next: (items) => {
        this.catalog.set(items);
        this.finish(message);
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  protected save(settings: EquipmentSettingsDto): void {
    this.start();
    this.api.equipmentUpdateSettings({ body: settings }).subscribe({
      next: (saved) => {
        this.settings.set(saved);
        this.finish('Regole salvate.');
      },
      error: (e: unknown) => this.fail(e),
    });
  }

  private start(): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
  }

  private finish(message: string): void {
    this.busy.set(false);
    this.notice.set(message);
  }

  private fail(e: unknown): void {
    this.busy.set(false);
    this.error.set(problemMessage(e));
  }
}
