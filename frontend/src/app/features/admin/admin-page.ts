import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { PiattaformaTenantService } from '@core/api/generated/services';
import { TenantStore } from '@core/tenant/tenant.store';

/**
 * Amministrazione della piattaforma (super admin): scelta del salone su cui lavorare.
 * Le impostazioni complete arrivano nella fase 5.
 */
@Component({
  selector: 'app-admin-page',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <h1>Amministrazione</h1>
      <label>
        Salone di lavoro
        <select [ngModel]="tenant.tenantId()" (ngModelChange)="tenant.set($event)">
          @for (t of tenants(); track t.id) {
            <option [value]="t.id">{{ t.name }} ({{ t.sector }})</option>
          }
        </select>
      </label>
    </section>
  `,
})
export class AdminPage {
  protected readonly tenant = inject(TenantStore);
  protected readonly tenants = toSignal(inject(PiattaformaTenantService).platformTenantList(), {
    initialValue: [],
  });
}
