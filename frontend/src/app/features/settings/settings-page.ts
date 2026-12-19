import { ChangeDetectionStrategy, Component } from '@angular/core';

/** Impostazioni della piattaforma (solo super admin): colori, immagini e template arrivano nella fase 5. */
@Component({
  selector: 'app-settings-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <h1>Impostazioni</h1>
      <p>Colori, immagini e template dell'interfaccia: in arrivo.</p>
    </section>
  `,
})
export class SettingsPage {}
