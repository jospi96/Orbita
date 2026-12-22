import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { MyEquipment } from './sections/my-equipment';
import { MyHours } from './sections/my-hours';
import { MyLeave } from './sections/my-leave';

type Tab = 'ore' | 'assenze' | 'dotazioni';

/** Area personale di chi lavora per l'azienda: le proprie ore, le ferie, i permessi e le dotazioni. */
@Component({
  selector: 'app-area-page',
  imports: [MyHours, MyLeave, MyEquipment],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <div class="page-header">
        <h1>Area personale</h1>
      </div>
      @if (tabs.length > 1) {
        <div class="tabs" role="tablist">
          @for (t of tabs; track t.id) {
            <button
              type="button"
              role="tab"
              [attr.aria-selected]="tab() === t.id"
              (click)="tab.set(t.id)"
            >
              {{ t.label }}
            </button>
          }
        </div>
      }
      @switch (tab()) {
        @case ('ore') {
          <app-my-hours />
        }
        @case ('assenze') {
          <app-my-leave />
        }
        @case ('dotazioni') {
          <app-my-equipment />
        }
      }
    </section>
  `,
})
export class AreaPage {
  private readonly session = inject(AuthSession);

  protected readonly tabs: readonly { id: Tab; label: string }[] = [
    ...(this.session.can('TIMESHEET_OWN') ? [{ id: 'ore', label: 'Le mie ore' } as const] : []),
    ...(this.session.can('ABSENCES_OWN')
      ? [{ id: 'assenze', label: 'Ferie e permessi' } as const]
      : []),
    ...(this.session.can('EQUIPMENT_OWN')
      ? [{ id: 'dotazioni', label: 'Hardware e licenze' } as const]
      : []),
  ];
  protected readonly tab = signal<Tab>(this.tabs[0]?.id ?? 'ore');
}
