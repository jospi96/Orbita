import { Injectable, signal } from '@angular/core';

const STORAGE_KEY = 'orbita.tenantId';

/**
 * Salone su cui si lavora: quello del login per lo staff, quello scelto dal super admin o quello del
 * link di prenotazione per i clienti.
 */
@Injectable({ providedIn: 'root' })
export class TenantStore {
  readonly tenantId = signal<string | null>(localStorage.getItem(STORAGE_KEY));

  set(id: string): void {
    localStorage.setItem(STORAGE_KEY, id);
    this.tenantId.set(id);
  }

  /** Nessun salone: il super admin lavora sulla piattaforma. */
  clear(): void {
    localStorage.removeItem(STORAGE_KEY);
    this.tenantId.set(null);
  }
}
