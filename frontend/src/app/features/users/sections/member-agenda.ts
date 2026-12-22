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
import { Observable } from 'rxjs';
import { MemberResponse } from '@core/api/generated/models';
import { AgendaUtentiInAgendaService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { Modal } from '@shared/ui/modal/modal';
import {
  AgendaContext,
  StaffDraft,
  newStaffDraft,
  operatorOf,
  staffDraftOf,
  toStaffRequest,
} from './agenda-staff';
import { AgendaFields } from './agenda-fields';

/** Mette in agenda un utente che c'è già, ne cambia i dati da operatore o lo toglie. */
@Component({
  selector: 'app-member-agenda',
  imports: [FormsModule, Alert, Modal, AgendaFields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [label]="member().displayName + ' in agenda'" (closed)="closed.emit()">
      <form class="stack" (ngSubmit)="save()">
        @if (error(); as message) {
          <app-alert>{{ message }}</app-alert>
        }
        @if (draft(); as d) {
          <app-agenda-fields
            [agenda]="agenda()"
            [linkable]="!operator()"
            [draft]="d"
            (draftChange)="draft.set($event)"
          />
          <div class="row">
            <button
              class="btn btn--primary"
              type="submit"
              [disabled]="busy() || !d.locationIds.length"
            >
              {{ working() ? 'Salva' : 'Metti in agenda' }}
            </button>
            @if (working()) {
              <button
                class="btn btn--danger"
                type="button"
                [disabled]="busy()"
                (click)="removeFromAgenda()"
              >
                Togli dall’agenda
              </button>
            }
          </div>
        }
      </form>
    </app-modal>
  `,
})
export class MemberAgenda implements OnInit {
  private readonly api = inject(AgendaUtentiInAgendaService);

  readonly member = input.required<MemberResponse>();
  readonly agenda = input.required<AgendaContext>();
  /** Messaggio da mostrare dopo il salvataggio. */
  readonly saved = output<string>();
  readonly closed = output<void>();

  protected readonly operator = computed(() => operatorOf(this.agenda(), this.member().userId));
  protected readonly working = computed(() => this.operator()?.active ?? false);
  protected readonly draft = signal<StaffDraft | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const operator = this.operator();
    this.draft.set(operator ? staffDraftOf(this.agenda(), operator) : newStaffDraft(this.agenda()));
  }

  protected save(): void {
    const draft = this.draft();
    if (draft) {
      this.run(
        this.api.staffMemberSave({ userId: this.member().userId, body: toStaffRequest(draft) }),
        `Dati in agenda di ${this.member().displayName} salvati.`,
      );
    }
  }

  protected removeFromAgenda(): void {
    this.run(
      this.api.staffMemberRemove({ userId: this.member().userId }),
      `${this.member().displayName} non è più in agenda.`,
    );
  }

  private run(request: Observable<unknown>, message: string): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: () => this.saved.emit(message),
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
