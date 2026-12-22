import { AuthSession } from './auth-session';
import { Permission } from './auth.models';
import { billsServicesOnly, homePath } from './home-path';

function session(...permissions: Permission[]): AuthSession {
  const can = (p: Permission) => permissions.includes(p);
  return {
    can,
    canAny: (list: readonly Permission[]) => list.some(can),
    loggedIn: () => true,
    superAdmin: () => false,
  } as unknown as AuthSession;
}

describe('homePath', () => {
  it('opens Consulenza even if the catalogue is there for the equipment', () => {
    const manager = session('CONSULTING_BILLING', 'INVOICES_READ', 'PRODUCTS_MANAGE');
    expect(homePath(manager)).toBe('/consulenza');
    expect(homePath(session('PERSONNEL_MANAGE', 'PRODUCTS_MANAGE', 'INVENTORY_MANAGE'))).toBe(
      '/personale',
    );
    expect(homePath(session('PRODUCTS_MANAGE', 'INVENTORY_MANAGE'))).toBe('/ecommerce/catalogo');
  });

  it('opens Consulenza for who bills only services', () => {
    const accountant = session('CONSULTING_BILLING', 'INVOICES_READ', 'INVOICES_MANAGE');
    expect(homePath(accountant)).toBe('/consulenza');
  });

  it('keeps the shop view when the company also sells online', () => {
    const accountant = session('CONSULTING_BILLING', 'INVOICES_READ', 'REPORTS_VIEW');
    expect(billsServicesOnly(accountant)).toBe(false);
    expect(homePath(accountant)).toBe('/ecommerce/fatturazione');
  });
});
