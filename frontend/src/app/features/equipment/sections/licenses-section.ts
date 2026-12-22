import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { SoftwareLicenseRequest, SoftwareLicenseResponse } from '@core/api/generated/models';
import { PersonaleDotazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import { formatDate, formatMoney } from '@shared/util/format';
import { Observable } from 'rxjs';

interface Draft {
  id: string | null;
  name: string;
  supplier: string;
  seats: number;
  seatCost: number | null;
  renewsOn: string;
  renewalMonths: number;
  note: string;
  active: boolean;
}

/** Licenze software: posti comprati, assegnati e liberi, e data di rinnovo. */
@Component({
  selector: 'app-licenses-section',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stack">
      @if (error() && !editing()) {
        <app-alert>{{ error() }}</app-alert>
      }
      @if (notice(); as message) {
        <app-alert tone="success">{{ message }}</app-alert>
      }
      <div class="row">
        <button class="btn btn--primary" type="button" (click)="edit(null)">Nuova licenza</button>
      </div>
      <div class="card scroll">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">Licenza</th>
              <th scope="col" class="num">Posti</th>
              <th scope="col" class="num">Assegnati</th>
              <th scope="col" class="num">Liberi</th>
              <th scope="col" class="num">Costo di un posto</th>
              <th scope="col">Rinnovo</th>
              <th scope="col"><span class="visually-hidden">Azioni</span></th>
            </tr>
          </thead>
          <tbody>
            @for (l of licenses(); track l.id) {
              <tr>
                <td>
                  {{ l.name }}
                  @if (!l.active) {
                    <span class="badge">Non più in uso</span>
                  }
                  @if (l.supplier) {
                    <small class="muted">{{ l.supplier }}</small>
                  }
                </td>
                <td class="num">{{ l.seats }}</td>
                <td class="num">{{ l.used }}</td>
                <td class="num">
                  @if (l.free < 0) {
                    <span class="badge badge--danger">Ne mancano {{ -l.free }}</span>
                  } @else {
                    {{ l.free }}
                  }
                  @if (l.requested) {
                    <small class="muted">
                      {{ l.requested }} {{ l.requested === 1 ? 'richiesto' : 'richiesti' }}
                    </small>
                  }
                </td>
                <td class="num">{{ l.seatCost === null ? '' : money(l.seatCost) }}</td>
                <td>
                  @if (l.renewsOn) {
                    {{ date(l.renewsOn) }}
                    @if (l.renewalDue) {
                      <span class="badge badge--warning">Da rinnovare</span>
                    }
                  } @else {
                    Senza scadenza
                  }
                </td>
                <td class="actions">
                  @if (l.renewsOn && l.active) {
                    <button
                      class="btn btn--ghost btn--small"
                      type="button"
                      [disabled]="busy()"
                      (click)="renew(l)"
                    >
                      Rinnovata
                    </button>
                  }
                  <button class="btn btn--ghost btn--small" type="button" (click)="edit(l)">
                    Modifica
                  </button>
                </td>
              </tr>
            } @empty {
              <tr>
                <td colspan="7" class="muted">Nessuna licenza ancora.</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </div>
    @if (editing(); as d) {
      <app-modal
        [label]="d.id ? 'Modifica la licenza' : 'Nuova licenza'"
        (closed)="editing.set(null)"
      >
        <form class="stack" #f="ngForm" (ngSubmit)="save(d)">
          @if (error(); as message) {
            <app-alert>{{ message }}</app-alert>
          }
          <div class="grid-2">
            <label class="field">
              Nome
              <input name="name" required maxlength="200" [(ngModel)]="d.name" />
            </label>
            <label class="field">
              Fornitore
              <input name="supplier" maxlength="200" [(ngModel)]="d.supplier" />
            </label>
            <label class="field">
              Posti comprati
              <input name="seats" type="number" min="0" required [(ngModel)]="d.seats" />
            </label>
            <label class="field">
              Costo di un posto per periodo, in euro
              <input name="seatCost" type="number" min="0" step="0.01" [(ngModel)]="d.seatCost" />
            </label>
            <label class="field">
              Prossimo rinnovo
              <input name="renewsOn" type="date" [(ngModel)]="d.renewsOn" />
              <small>Vuoto se non scade.</small>
            </label>
            <label class="field">
              Si rinnova ogni, in mesi
              <input
                name="renewalMonths"
                type="number"
                min="1"
                max="120"
                required
                [(ngModel)]="d.renewalMonths"
              />
            </label>
          </div>
          <label class="field">
            Nota
            <input name="note" maxlength="1000" [(ngModel)]="d.note" />
            <small>Non scrivere qui chiavi o password.</small>
          </label>
          <label class="check">
            <input name="active" type="checkbox" [(ngModel)]="d.active" />
            Si può chiedere e assegnare
          </label>
          <div class="row">
            <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
              Salva
            </button>
          </div>
        </form>
      </app-modal>
    }
  `,
  styles: `
    .scroll {
      overflow-x: auto;
    }
    .num {
      text-align: right;
    }
    td small {
      display: block;
    }
    .actions {
      white-space: nowrap;
    }
  `,
})
export class LicensesSection {
  private readonly api = inject(PersonaleDotazioniService);

  protected readonly date = formatDate;
  protected readonly money = formatMoney;
  protected readonly licenses = signal<SoftwareLicenseResponse[]>([]);
  protected readonly editing = signal<Draft | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected edit(license: SoftwareLicenseResponse | null): void {
    this.error.set(null);
    this.notice.set(null);
    this.editing.set({
      id: license?.id ?? null,
      name: license?.name ?? '',
      supplier: license?.supplier ?? '',
      seats: license?.seats ?? 1,
      seatCost: license?.seatCost ?? null,
      renewsOn: license?.renewsOn ?? '',
      renewalMonths: license?.renewalMonths ?? 12,
      note: license?.note ?? '',
      active: license?.active ?? true,
    });
  }

  protected save(draft: Draft): void {
    const body: SoftwareLicenseRequest = {
      name: draft.name.trim(),
      supplier: draft.supplier.trim() || undefined,
      seats: draft.seats,
      seatCost: draft.seatCost ?? undefined,
      renewsOn: draft.renewsOn || undefined,
      renewalMonths: draft.renewalMonths,
      note: draft.note.trim() || undefined,
      active: draft.active,
    };
    this.run(
      draft.id
        ? this.api.equipmentUpdateLicense({ id: draft.id, body })
        : this.api.equipmentCreateLicense({ body }),
      `Licenza ${body.name} salvata.`,
    );
  }

  protected renew(license: SoftwareLicenseResponse): void {
    if (
      confirm(`Segnare ${license.name} come rinnovata per altri ${license.renewalMonths} mesi?`)
    ) {
      this.run(this.api.equipmentRenewLicense({ id: license.id }), `${license.name} rinnovata.`);
    }
  }

  private run(request: Observable<SoftwareLicenseResponse>, message: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.notice.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.editing.set(null);
        this.notice.set(message);
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private load(): void {
    this.api.equipmentLicenses().subscribe({
      next: (list) => this.licenses.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }
}
