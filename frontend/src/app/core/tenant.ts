import { Injectable, signal } from '@angular/core';

const STORAGE_KEY = 'crm.tenantId';

/**
 * Tenant corrente. Provvisorio: in futuro arrivera' dal login (staff) o dal dominio/link del salone (clienti).
 */
@Injectable({ providedIn: 'root' })
export class TenantStore {
  readonly tenantId = signal<string | null>(localStorage.getItem(STORAGE_KEY));

  set(id: string): void {
    localStorage.setItem(STORAGE_KEY, id);
    this.tenantId.set(id);
  }
}
