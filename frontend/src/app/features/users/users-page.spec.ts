import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import {
  LocationResponse,
  MemberResponse,
  OperatorResponse,
  ProfileCatalogResponse,
} from '@core/api/generated/models';
import { UsersPage } from './users-page';

const ADMIN: MemberResponse = {
  userId: 'u1',
  email: 'admin@negozio.it',
  displayName: 'Ada Admin',
  phone: null,
  active: true,
  roles: ['ADMIN'],
  profiles: [],
  accountEditable: true,
  manageable: false,
};
const CLERK: MemberResponse = {
  ...ADMIN,
  userId: 'u2',
  email: 'carla@negozio.it',
  displayName: 'Carla',
  roles: [],
  profiles: [{ id: 'p1', name: 'Solo ordini' }],
  accountEditable: false,
  manageable: true,
};
const CATALOG: ProfileCatalogResponse = {
  roles: [{ role: 'ADMIN', permissions: ['USERS_MANAGE'], members: 1, grantable: true }],
  profiles: [
    {
      id: 'p1',
      name: 'Solo ordini',
      description: null,
      permissions: ['ORDERS_MANAGE'],
      members: 1,
      grantable: true,
    },
  ],
  permissions: ['ORDERS_MANAGE', 'QUOTES_MANAGE', 'USERS_MANAGE'],
};

const CENTRO: LocationResponse = {
  id: 'l1',
  name: 'Centro',
  address: null,
  timeZone: 'Europe/Rome',
  active: true,
  openingHours: [],
};
const CARLA: OperatorResponse = {
  id: 'o1',
  displayName: 'Carla',
  priority: 1,
  bookableOnline: true,
  active: true,
  locationIds: ['l1'],
  categoryIds: [],
  skillIds: [],
  color: null,
  userId: null,
};

describe('UsersPage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<UsersPage>;
  let root: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UsersPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(UsersPage);
    root = fixture.nativeElement as HTMLElement;
    TestBed.tick();
    await flushLists();
  });

  afterEach(() => http.verify());

  it('lists the users and offers actions only on those who can be managed', () => {
    const rows = root.querySelectorAll('tbody tr');
    expect(rows[0].textContent).toContain('Amministratore');
    expect(rows[0].querySelectorAll('button')).toHaveLength(0);
    expect(rows[1].textContent).toContain('Solo ordini');
    // L'account condiviso con altre aziende non ha il cambio password.
    expect(labels(rows[1])).toEqual(['Modifica', 'Sospendi', 'Rimuovi']);
  });

  it('changes only the profiles of an account shared with other companies', async () => {
    click('Modifica');
    await fixture.whenStable();
    expect(root.querySelector<HTMLInputElement>('input[name=email]')!.disabled).toBe(true);
    root.querySelector<HTMLInputElement>('input[name=profile-ADMIN]')!.click();
    await fixture.whenStable();
    click('Salva');
    const request = http.expectOne((r) => r.method === 'PUT' && r.url.endsWith('/users/u2'));
    expect(request.request.body).toMatchObject({
      email: 'carla@negozio.it',
      roles: ['ADMIN'],
      profileIds: ['p1'],
    });
    request.flush(CLERK);
    await flushLists();
    expect(root.textContent).toContain('Carla salvato.');
  });

  it('asks for confirmation before removing a user', async () => {
    click('Rimuovi');
    await fixture.whenStable();
    http.expectNone((r) => r.method === 'DELETE');
    click('Conferma');
    http.expectOne((r) => r.method === 'DELETE' && r.url.endsWith('/users/u2')).flush(null);
    await flushLists();
  });

  it('creates a profile with the chosen permissions', async () => {
    click('Profili e permessi');
    await fixture.whenStable();
    click('Nuovo profilo');
    await fixture.whenStable();
    const name = root.querySelector<HTMLInputElement>('input[name=name]')!;
    name.value = 'Commerciale';
    name.dispatchEvent(new Event('input'));
    root.querySelector<HTMLInputElement>('input[name=QUOTES_MANAGE]')!.click();
    await fixture.whenStable();
    click('Salva profilo');
    const request = http.expectOne((r) => r.method === 'POST' && r.url.endsWith('/profiles'));
    expect(request.request.body).toMatchObject({
      name: 'Commerciale',
      permissions: ['QUOTES_MANAGE'],
    });
    request.flush({ ...CATALOG.profiles[0], id: 'p2', name: 'Commerciale' });
    await flushLists();
  });

  it('creates a user who works in the agenda in one step', async () => {
    click('Rimuovi');
    await fixture.whenStable();
    click('Conferma');
    http.expectOne((r) => r.method === 'DELETE').flush(null);
    http.expectOne((r) => r.url.endsWith('/users')).flush([ADMIN]);
    // L'elenco dei permessi dice che l'azienda ha l'agenda.
    http
      .expectOne((r) => r.url.endsWith('/profiles'))
      .flush({ ...CATALOG, permissions: ['USERS_MANAGE', 'STAFF_MANAGE'] });
    http.expectOne((r) => r.url.endsWith('/agenda/operators')).flush([CARLA]);
    http.expectOne((r) => r.url.endsWith('/locations')).flush([CENTRO]);
    http.expectOne((r) => r.url.endsWith('/skills')).flush([]);
    await fixture.whenStable();
    expect(root.textContent).toContain('In agenda senza un account: Carla.');

    click('Nuovo utente');
    await fixture.whenStable();
    fill('name', 'Bea Prova');
    fill('email', 'bea@salone.it');
    const password = root.querySelector<HTMLInputElement>('app-password-input input')!;
    password.value = 'Password-di-prova-1';
    password.dispatchEvent(new Event('input'));
    root.querySelector<HTMLInputElement>('input[name=profile-ADMIN]')!.click();
    root.querySelector<HTMLInputElement>('input[name=inAgenda]')!.click();
    await fixture.whenStable();
    click('Crea utente');
    const request = http.expectOne((r) => r.url.endsWith('/agenda/staff-members'));
    expect(request.request.body).toMatchObject({
      user: { displayName: 'Bea Prova', roles: ['ADMIN'] },
      staff: { locationIds: ['l1'], shiftsFromOpeningHours: true },
    });
    request.flush(CLERK);
    await flushLists();
  });

  function fill(name: string, value: string): void {
    const field = root.querySelector<HTMLInputElement>(`input[name=${name}]`)!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
  }

  async function flushLists(): Promise<void> {
    http.expectOne((r) => r.url.endsWith('/users')).flush([ADMIN, CLERK]);
    http.expectOne((r) => r.url.endsWith('/profiles')).flush(CATALOG);
    await fixture.whenStable();
  }

  function labels(element: Element): string[] {
    return Array.from(element.querySelectorAll('button')).map((b) => b.textContent.trim());
  }

  function click(label: string): void {
    Array.from(root.querySelectorAll('button'))
      .find((b) => b.textContent.trim() === label)!
      .click();
  }
});
