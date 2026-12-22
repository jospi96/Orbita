import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivityDto } from '@core/api/generated/models';
import { ConsulenzaImpostazioniService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';

/** Attività interne su cui i consulenti scrivono le ore che non si fatturano. */
@Component({
  selector: 'app-activities-form',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="card stack" #f="ngForm" (ngSubmit)="save()">
      <h2>Attività interne</h2>
      <p class="muted">Ore che non si fatturano a nessuno, come formazione e riunioni.</p>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (saved()) {
        <app-alert tone="success">Attività salvate.</app-alert>
      }
      @for (a of activities(); track $index) {
        <div class="row">
          <label class="field name">
            Nome
            <input [name]="'name' + $index" required maxlength="100" [(ngModel)]="a.name" />
          </label>
          @if (a.id) {
            <label class="check">
              <input type="checkbox" [name]="'active' + $index" [(ngModel)]="a.active" />
              Si può scegliere
            </label>
          } @else {
            <button class="btn btn--danger" type="button" (click)="remove($index)">Togli</button>
          }
        </div>
      }
      <div class="row">
        <button class="btn" type="button" (click)="add()">Aggiungi un’attività</button>
        <button class="btn btn--primary" type="submit" [disabled]="busy() || f.invalid">
          Salva le attività
        </button>
      </div>
    </form>
  `,
  styles: `
    h2 {
      margin: 0;
    }
    .name {
      flex: 1 1 14rem;
      max-width: 28rem;
    }
    .check {
      padding-bottom: 0.6rem;
    }
  `,
})
export class ActivitiesForm {
  private readonly api = inject(ConsulenzaImpostazioniService);

  protected readonly activities = signal<ActivityDto[]>([]);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.consultingSettingsActivities().subscribe({
      next: (list) => this.activities.set(list),
      error: (e: unknown) => this.error.set(problemMessage(e)),
    });
  }

  protected add(): void {
    this.activities.update((list) => [...list, { id: null, name: '', active: true }]);
  }

  protected remove(index: number): void {
    this.activities.update((list) => list.filter((_, i) => i !== index));
  }

  protected save(): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    this.api.consultingSettingsUpdateActivities({ body: this.activities() }).subscribe({
      next: (list) => {
        this.busy.set(false);
        this.saved.set(true);
        this.activities.set(list);
      },
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(problemMessage(e));
      },
    });
  }
}
