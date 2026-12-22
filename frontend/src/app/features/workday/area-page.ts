import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { MyEquipment } from './sections/my-equipment';
import { MyExpenses } from './sections/my-expenses';
import { MyHours } from './sections/my-hours';
import { MyLeave } from './sections/my-leave';
import { MyPayslips } from './sections/my-payslips';

type Tab = 'ore' | 'assenze' | 'spese' | 'dotazioni' | 'cedolini';

/** Area personale di chi lavora per l'azienda: le proprie ore, le ferie, le note spese e le dotazioni. */
@Component({
  selector: 'app-area-page',
  imports: [MyHours, MyLeave, MyExpenses, MyEquipment, MyPayslips],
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
        @case ('spese') {
          <app-my-expenses />
        }
        @case ('dotazioni') {
          <app-my-equipment />
        }
        @case ('cedolini') {
          <app-my-payslips />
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
    ...(this.session.can('EXPENSES_OWN') ? [{ id: 'spese', label: 'Note spese' } as const] : []),
    ...(this.session.can('EQUIPMENT_OWN')
      ? [{ id: 'dotazioni', label: 'Hardware e licenze' } as const]
      : []),
    ...(this.session.can('PAYSLIPS_OWN')
      ? [{ id: 'cedolini', label: 'I miei cedolini' } as const]
      : []),
  ];
  protected readonly tab = signal<Tab>(this.tabs[0]?.id ?? 'ore');
}
