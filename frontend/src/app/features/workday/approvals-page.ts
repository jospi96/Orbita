import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AuthSession } from '@core/auth/auth-session';
import { TeamEquipment } from './sections/team-equipment';
import { TeamExpenses } from './sections/team-expenses';
import { TeamHours } from './sections/team-hours';
import { TeamLeave } from './sections/team-leave';

/** Ore, assenze, note spese e richieste di dotazioni a cui rispondere, in una pagina sola. */
@Component({
  selector: 'app-approvals-page',
  imports: [TeamHours, TeamLeave, TeamExpenses, TeamEquipment],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <div class="page-header">
        <h1>Approvazioni</h1>
      </div>
      <div class="stack">
        @if (team) {
          <app-team-leave />
          <app-team-expenses />
        }
        <app-team-equipment />
        @if (team) {
          <app-team-hours />
        }
      </div>
    </section>
  `,
})
export class ApprovalsPage {
  private readonly session = inject(AuthSession);

  /** Chi dà solo il secondo via libera alle spese non risponde a ore e assenze. */
  protected readonly team =
    this.session.can('TEAM_APPROVE') || this.session.can('PERSONNEL_MANAGE');
}
