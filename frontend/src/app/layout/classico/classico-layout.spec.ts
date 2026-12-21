import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ThemeResponse } from '@core/api/generated/models';
import { ClassicoLayout } from './classico-layout';

const THEME: ThemeResponse = {
  tenantId: 't1',
  tenantName: 'Salone Demo',
  tenantActive: true,
  inherited: true,
  template: 'CLASSICO',
  primaryColor: '#4F46E5',
  secondaryColor: '#0EA5E9',
  backgroundColor: '#F5F6FA',
  surfaceColor: '#FFFFFF',
  textColor: '#1F2937',
  fontFamily: 'Inter',
  radiusPx: 12,
  logoId: null,
  logoUrl: null,
  faviconId: null,
  faviconUrl: null,
  coverId: null,
  coverUrl: null,
};

describe('ClassicoLayout', () => {
  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [ClassicoLayout],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  it('shows the public navigation and the salon name to anonymous visitors', async () => {
    const fixture = TestBed.createComponent(ClassicoLayout);
    TestBed.tick();
    TestBed.inject(HttpTestingController)
      .match((r) => r.url.endsWith('/appearance'))
      .forEach((r) => r.flush(THEME));
    await fixture.whenStable();
    const header = (fixture.nativeElement as HTMLElement).querySelector('header')!;
    const links = header.querySelectorAll('nav a, .account a');
    expect(Array.from(links).map((a) => a.textContent?.trim())).toEqual(['Prenota', 'Accedi']);
    expect(header.querySelector('.brand')?.textContent?.trim()).toBe('Salone Demo');
    expect(document.documentElement.style.getPropertyValue('--color-primary')).toBe('#4F46E5');
  });

  it('hides booking, agenda and salon admin from a shop without the agenda module', async () => {
    localStorage.setItem(
      'orbita.session',
      JSON.stringify({
        accessToken: 'a',
        refreshToken: 'r',
        user: {
          id: 'u1',
          email: 'admin@negozio-demo.it',
          displayName: 'Admin negozio',
          tenantId: 't2',
          superAdmin: false,
          roles: ['ADMIN'],
          permissions: [
            'PRODUCTS_MANAGE',
            'EXTENSIONS_MANAGE',
            'INVENTORY_MANAGE',
            'USERS_MANAGE',
            'LOCATIONS_CONFIGURE',
          ],
          memberships: [],
        },
      }),
    );
    const fixture = TestBed.createComponent(ClassicoLayout);
    TestBed.tick();
    TestBed.inject(HttpTestingController)
      .match((r) => r.url.endsWith('/appearance'))
      .forEach((r) => r.flush({ ...THEME, tenantName: 'Negozio Demo' }));
    await fixture.whenStable();
    const nav = (fixture.nativeElement as HTMLElement).querySelector('nav')!;
    expect(Array.from(nav.querySelectorAll('a')).map((a) => a.textContent?.trim())).toEqual([
      'E-commerce',
      'Magazzino',
    ]);
  });
});
