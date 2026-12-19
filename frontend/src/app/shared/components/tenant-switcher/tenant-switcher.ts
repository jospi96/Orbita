import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, of } from 'rxjs';
import { PiattaformaTenantService } from '@core/api/generated/services';
import { TenantStore } from '@core/tenant/tenant.store';

/** Scelta del salone su cui lavora il super admin. Vale per agenda, gestione e prenotazione. */
@Component({
  selector: 'app-tenant-switcher',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <label class="switcher">
      <span class="visually-hidden">Salone di lavoro</span>
      <select (change)="choose($event)">
        <option value="" [selected]="!tenant.tenantId()">Piattaforma</option>
        @for (t of tenants(); track t.id) {
          <option [value]="t.id" [selected]="t.id === tenant.tenantId()">
            {{ t.name }}{{ t.active ? '' : ' (sospeso)' }}
          </option>
        }
      </select>
    </label>
  `,
  styles: `
    select {
      max-width: 14rem;
    }
  `,
})
export class TenantSwitcher {
  protected readonly tenant = inject(TenantStore);
  protected readonly tenants = toSignal(
    inject(PiattaformaTenantService)
      .platformTenantList()
      .pipe(catchError(() => of([]))),
    { initialValue: [] },
  );

  protected choose(event: Event): void {
    const id = (event.target as HTMLSelectElement).value;
    if (id) {
      this.tenant.set(id);
    } else {
      this.tenant.clear();
    }
  }
}
