import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { TenantResponse } from '@core/api/generated/models';
import { PiattaformaTenantService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { MODULES, ModuleCode, SECTOR_LABELS } from './labels';

type Sector = TenantResponse['sector'];

/** Elenco dei saloni: creazione, sospensione, riattivazione e moduli attivi. */
@Component({
  selector: 'app-tenants-section',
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

      <form class="card row" (ngSubmit)="create()">
        <label class="field">
          Nome del salone
          <input name="name" required maxlength="120" [(ngModel)]="newName" />
        </label>
        <label class="field">
          Settore
          <select name="sector" [(ngModel)]="newSector">
            @for (s of sectors; track s) {
              <option [value]="s">{{ sectorLabels[s] }}</option>
            }
          </select>
        </label>
        <button class="btn btn--primary" type="submit" [disabled]="busy() || !newName.trim()">
          Crea salone
        </button>
      </form>

      <div class="card">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Salone</th>
              <th scope="col">Settore</th>
              <th scope="col">Moduli</th>
              <th scope="col">Stato</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (t of tenants(); track t.id) {
              <tr>
                <td>{{ t.name }}</td>
                <td>{{ sectorLabels[t.sector] }}</td>
                <td>
                  <div class="row">
                    @for (m of modules; track m.code) {
                      <label class="check">
                        <input
                          type="checkbox"
                          [checked]="t.modules.includes(m.code)"
                          [disabled]="busy()"
                          (change)="toggleModule(t, m.code)"
                        />
                        {{ m.label }}
                      </label>
                    }
                  </div>
                </td>
                <td>
                  @if (t.active) {
                    <span class="badge badge--success">Attivo</span>
                  } @else {
                    <span class="badge badge--danger">Sospeso</span>
                  }
                </td>
                <td>
                  @if (t.active) {
                    <button
                      class="btn btn--danger btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="suspend(t)"
                    >
                      Sospendi
                    </button>
                  } @else {
                    <button
                      class="btn btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="activate(t)"
                    >
                      Riattiva
                    </button>
                  }
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="muted">Nessun salone.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
  `,
})
export class TenantsSection {
  private readonly api = inject(PiattaformaTenantService);

  protected readonly modules = MODULES;
  protected readonly sectorLabels = SECTOR_LABELS;
  protected readonly sectors = Object.keys(SECTOR_LABELS) as Sector[];

  protected readonly tenants = signal<TenantResponse[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected newName = '';
  protected newSector: Sector = 'HAIRDRESSER';

  constructor() {
    this.reload();
  }

  protected create(): void {
    const name = this.newName.trim();
    this.run(this.api.platformTenantCreate({ body: { name, sector: this.newSector } }), (t) => {
      this.newName = '';
      this.tenants.update((list) => [...list, t]);
      this.notice.set(`Salone "${t.name}" creato.`);
    });
  }

  protected suspend(tenant: TenantResponse): void {
    this.run(this.api.platformTenantSuspend({ id: tenant.id }), (t) => {
      this.replace(t);
      this.notice.set(`"${t.name}" sospeso: le prenotazioni online sono bloccate.`);
    });
  }

  protected activate(tenant: TenantResponse): void {
    this.run(this.api.platformTenantActivate({ id: tenant.id }), (t) => {
      this.replace(t);
      this.notice.set(`"${t.name}" di nuovo attivo.`);
    });
  }

  protected toggleModule(tenant: TenantResponse, code: ModuleCode): void {
    const modules = tenant.modules.includes(code)
      ? tenant.modules.filter((m) => m !== code)
      : [...tenant.modules, code];
    this.run(this.api.platformTenantUpdateModules({ id: tenant.id, body: { modules } }), (t) => {
      this.replace(t);
      this.notice.set(`Moduli di "${t.name}" aggiornati.`);
    });
  }

  private reload(): void {
    this.api.platformTenantList().subscribe({
      next: (list) => this.tenants.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  private replace(updated: TenantResponse): void {
    this.tenants.update((list) => list.map((t) => (t.id === updated.id ? updated : t)));
  }

  /** Esegue una modifica; se fallisce mostra l'errore e ricarica l'elenco per tornare allo stato vero. */
  private run<T>(request: Observable<T>, done: (value: T) => void): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: (value) => {
        this.busy.set(false);
        done(value);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
        this.reload();
      },
    });
  }
}
