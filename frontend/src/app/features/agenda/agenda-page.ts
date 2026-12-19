import { ChangeDetectionStrategy, Component } from '@angular/core';

/** Agenda dello staff (RF-20/21): vista giorno/settimana per operatore. Arriva nella fase 6. */
@Component({
  selector: 'app-agenda-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <h1>Agenda</h1>
      <p>Vista giorno/settimana per operatore: in arrivo.</p>
    </section>
  `,
})
export class AgendaPage {}
