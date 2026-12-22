import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LocationResponse, OpeningHoursDto } from '@core/api/generated/models';
import { SediService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';

/** Nome e indirizzo di una sede nuova o esistente. */
@Component({
  selector: 'app-location-editor',
  imports: [FormsModule, Alert, Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal
      [label]="location() ? 'Modifica ' + location()!.name : 'Nuova sede'"
      (closed)="closed.emit()"
    >
      <form class="stack" (ngSubmit)="save()" #f="ngForm">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        <label class="field">
          Nome
          <input
            name="name"
            required
            maxlength="200"
            placeholder="Per esempio: Sede centro"
            [(ngModel)]="name"
          />
        </label>
        <label class="field">
          Indirizzo (facoltativo)
          <input name="address" maxlength="300" [(ngModel)]="address" />
        </label>
        <div class="row">
          <button
            class="btn btn--primary"
            type="submit"
            [disabled]="busy() || f.invalid || !name.trim()"
          >
            {{ location() ? 'Salva' : 'Crea sede' }}
          </button>
        </div>
      </form>
    </app-modal>
  `,
})
export class LocationEditor implements OnInit {
  private readonly api = inject(SediService);

  readonly location = input.required<LocationResponse | null>();
  /** Orari con cui nasce una sede nuova. */
  readonly initialHours = input.required<OpeningHoursDto[]>();
  readonly saved = output<LocationResponse>();
  readonly closed = output<void>();

  protected name = '';
  protected address = '';
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.name = this.location()?.name ?? '';
    this.address = this.location()?.address ?? '';
  }

  protected save(): void {
    const location = this.location();
    const body = { name: this.name.trim(), address: this.address.trim() || undefined };
    this.busy.set(true);
    this.error.set(null);
    const request = location
      ? this.api.locationUpdate({ id: location.id, body })
      : this.api.locationCreate({ body: { ...body, openingHours: this.initialHours() } });
    request.subscribe({
      next: (saved) => this.saved.emit(saved),
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
