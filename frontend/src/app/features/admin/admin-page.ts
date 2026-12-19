import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { catchError, of } from 'rxjs';
import { PiattaformaTenantService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { TenantStore } from '@core/tenant/tenant.store';
import { Alert } from '@shared/ui/alert/alert';

/**
 * Amministrazione della piattaforma (super admin): scelta del salone su cui lavorare.
 * Le impostazioni complete arrivano nella fase 5.
 */
@Component({
  selector: 'app-admin-page',
  imports: [FormsModule, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="page">
      <h1>Amministrazione</h1>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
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
  protected readonly error = signal<string | null>(null);
  protected readonly tenants = toSignal(
    inject(PiattaformaTenantService)
      .platformTenantList()
      .pipe(
        catchError((e: unknown) => {
          this.error.set(problemMessage(e));
          return of([]);
        }),
      ),
    { initialValue: [] },
  );
}
