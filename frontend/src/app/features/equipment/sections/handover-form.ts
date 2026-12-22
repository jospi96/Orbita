import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  EmployeeSummary,
  EquipmentRequestResponse,
  HandoverRequest,
  LoanStock,
  SerialResponse,
  SoftwareLicenseResponse,
} from '@core/api/generated/models';
import { PersonaleDotazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { freeLabel } from '@shared/util/equipment-labels';
import { ItemSearch } from './item-search';

type Kind = EquipmentRequestResponse['kind'];

/** Consegna di una dotazione, per una richiesta approvata o a una persona scelta. */
@Component({
  selector: 'app-handover-form',
  imports: [FormsModule, Alert, ItemSearch],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="stack" #f="ngForm" (ngSubmit)="submit()">
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (request(); as r) {
        <p>
          {{ r.employeeName }} ha chiesto <strong>{{ r.name }}</strong>.
          <span class="muted">{{ r.motive }}</span>
        </p>
      } @else {
        <label class="field">
          Persona
          <select
            name="person"
            required
            [ngModel]="personId()"
            (ngModelChange)="personId.set($event)"
          >
            <option value="" disabled>Scegli</option>
            @for (p of people(); track p.id) {
              <option [value]="p.id">{{ p.name }}</option>
            }
          </select>
        </label>
      }
      <label class="field">
        Cosa consegni
        <select name="kind" [ngModel]="kind()" (ngModelChange)="kind.set($event)">
          <option value="HARDWARE">Articolo del magazzino</option>
          <option value="LICENSE">Licenza</option>
          <option value="OTHER">Altro, non a magazzino</option>
        </select>
      </label>
      @switch (kind()) {
        @case ('HARDWARE') {
          @if (item(); as i) {
            <p>
              <strong>{{ i.name }}</strong><span class="muted"
                >, {{ free(i) || 'giacenza non seguita' }}</span
              >
              <button class="btn btn--ghost btn--small" type="button" (click)="item.set(null)">
                Cambia
              </button>
            </p>
            @if (i.trackSerials) {
              <label class="field">
                Numero di serie
                <select
                  name="serialId"
                  required
                  [ngModel]="serialId()"
                  (ngModelChange)="serialId.set($event)"
                >
                  <option value="" disabled>Scegli</option>
                  @for (s of serials(); track s.id) {
                    <option [value]="s.id">{{ s.serial }}, {{ s.warehouseName }}</option>
                  }
                </select>
              </label>
            }
          } @else {
            <app-item-search (picked)="choose($event)" />
          }
        }
        @case ('LICENSE') {
          <label class="field">
            Licenza
            <select
              name="license"
              required
              [ngModel]="licenseId()"
              (ngModelChange)="licenseId.set($event)"
            >
              <option value="" disabled>Scegli</option>
              @for (l of licenses(); track l.id) {
                <option [value]="l.id">
                  {{ l.name }}, {{ l.seats - l.used }} posti non assegnati
                </option>
              }
            </select>
          </label>
        }
        @default {
          <label class="field">
            Descrizione
            <input
              name="description"
              required
              maxlength="300"
              [ngModel]="description()"
              (ngModelChange)="description.set($event)"
            />
          </label>
        }
      }
      @if (kind() === 'OTHER' || (kind() === 'HARDWARE' && item() && !item()?.trackSerials)) {
        <label class="field">
          Numero di serie, se c’è
          <input
            name="serial"
            maxlength="100"
            [ngModel]="serial()"
            (ngModelChange)="serial.set($event)"
          />
        </label>
      }
      <label class="field">
        Nota
        <input name="note" maxlength="500" [ngModel]="note()" (ngModelChange)="note.set($event)" />
      </label>
      <div class="row">
        <button
          class="btn btn--primary"
          type="submit"
          [disabled]="busy() || f.invalid || !complete()"
        >
          Consegna
        </button>
      </div>
    </form>
  `,
  styles: `
    p {
      margin: 0;
    }
  `,
})
export class HandoverForm implements OnInit {
  private readonly api = inject(PersonaleDotazioniService);

  readonly request = input<EquipmentRequestResponse>();
  readonly delivered = output<string>();

  protected readonly free = freeLabel;
  protected readonly people = signal<EmployeeSummary[]>([]);
  protected readonly licenses = signal<SoftwareLicenseResponse[]>([]);
  protected readonly serials = signal<SerialResponse[]>([]);
  protected readonly personId = signal('');
  protected readonly kind = signal<Kind>('HARDWARE');
  protected readonly item = signal<LoanStock | null>(null);
  protected readonly serialId = signal('');
  protected readonly licenseId = signal('');
  protected readonly description = signal('');
  protected readonly serial = signal('');
  protected readonly note = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly complete = computed(() => this.kind() !== 'HARDWARE' || this.item() !== null);

  ngOnInit(): void {
    const request = this.request();
    this.api.equipmentLicenses().subscribe({
      next: (list) => this.licenses.set(list.filter((l) => l.active)),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
    if (!request) {
      this.api.equipmentPeople().subscribe({
        next: (people) => this.people.set(people),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
      return;
    }
    this.kind.set(request.kind);
    this.licenseId.set(request.licenseId ?? '');
    this.description.set(request.kind === 'OTHER' ? request.name : '');
    if (request.variantId) {
      this.preselect(request.variantId);
    }
  }

  /** L'articolo chiesto potrebbe non essere più fra quelli che si possono chiedere: allora si cerca. */
  private preselect(variantId: string): void {
    this.api.equipmentCatalog().subscribe({
      next: (items) => {
        const asked = items.find((i) => i.variantId === variantId);
        if (asked) {
          this.choose(asked);
        }
      },
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected choose(item: LoanStock): void {
    this.item.set(item);
    this.serialId.set('');
    this.serials.set([]);
    if (item.trackSerials) {
      this.api.equipmentFreeSerials({ variantId: item.variantId }).subscribe({
        next: (serials) => this.serials.set(serials),
        error: (e: unknown) => this.error.set(problemMessage(e)),
      });
    }
  }

  protected submit(): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.equipmentHandOver({ body: this.body() }).subscribe({
      next: (given) => {
        this.busy.set(false);
        this.delivered.emit(`${given.name} consegnato a ${given.employeeName}.`);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }

  private body(): HandoverRequest {
    const kind = this.kind();
    const item = kind === 'HARDWARE' ? this.item() : null;
    return {
      requestId: this.request()?.id,
      employeeId: this.request() ? undefined : this.personId(),
      variantId: item?.variantId,
      serialId: item?.trackSerials ? this.serialId() : undefined,
      licenseId: kind === 'LICENSE' ? this.licenseId() : undefined,
      description: kind === 'OTHER' ? this.description().trim() : undefined,
      serial:
        kind === 'LICENSE' || item?.trackSerials ? undefined : this.serial().trim() || undefined,
      note: this.note().trim() || undefined,
    };
  }
}
