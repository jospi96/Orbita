import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { TenantStore } from '../../core/tenant';
import { TenantSummary } from '../../core/api.models';
import { API_BASE } from '../../core/api.config';

/**
 * Amministrazione. Per ora: scelta del tenant di lavoro (provvisoria, finche' non c'e' il login).
 * Da implementare: catalogo, competenze (matrice operatori x competenze), staff, orari, regole.
 */
@Component({
  selector: 'app-admin-page',
  imports: [FormsModule],
  template: `
    <section class="placeholder">
      <h1>Amministrazione</h1>
      <label>
        Tenant di lavoro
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
  protected readonly tenants = signal<TenantSummary[]>([]);

  constructor() {
    inject(HttpClient)
      .get<TenantSummary[]>(`${API_BASE}/platform/tenants`)
      .subscribe((t) => this.tenants.set(t));
  }
}
