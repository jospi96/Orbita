import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TeamHours } from './sections/team-hours';
import { TeamLeave } from './sections/team-leave';

/** Ore e assenze a cui rispondere, in una pagina sola. */
@Component({
  selector: 'app-approvals-page',
  imports: [TeamHours, TeamLeave],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page page--wide">
      <div class="page-header">
        <h1>Approvazioni</h1>
      </div>
      <div class="stack">
        <app-team-leave />
        <app-team-hours />
      </div>
    </section>
  `,
})
export class ApprovalsPage {}
