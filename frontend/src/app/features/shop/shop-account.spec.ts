import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ShopAccountSessionResponse } from '@core/api/generated/models';
import { Router, provideRouter } from '@angular/router';
import { tokenResponse } from '@core/testing/fixtures';
import { ShopAccountPage } from './shop-account';
import { ShopAccountState } from './shop-account.state';

const SESSION: ShopAccountSessionResponse = {
  token: 'segreto',
  expiresAt: '2027-04-01T10:00:00Z',
  account: {
    email: 'anna@example.com',
    firstName: 'Anna',
    lastName: 'Rossi',
    phone: null,
    emailVerified: false,
    hasPassword: true,
  },
  cartToken: 'cart-unito',
};

describe('ShopAccountState', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('keeps the session and switches to the merged cart after the login', () => {
    const state = TestBed.inject(ShopAccountState);
    state.login('anna@example.com', 'password-lunga').subscribe();
    http.expectOne((r) => r.url.endsWith('/shop/account/login')).flush(SESSION);
    http
      .expectOne((r) => r.url.endsWith('/shop/carts/cart-unito'))
      .flush(null, {
        status: 404,
        statusText: 'Not Found',
      });

    expect(state.loggedIn()).toBe(true);
    expect(state.header()).toEqual({ 'X-Shop-Account': 'segreto' });
    expect(localStorage.getItem('orbita.shop.account')).toBe('segreto');
  });

  it('forgets a session that is no longer valid', () => {
    localStorage.setItem('orbita.shop.account', 'scaduta');
    const state = TestBed.inject(ShopAccountState);
    state.restore();
    const request = http.expectOne((r) => r.url.endsWith('/shop/account'));
    expect(request.request.headers.get('X-Shop-Account')).toBe('scaduta');
    request.flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(state.loggedIn()).toBe(false);
    expect(localStorage.getItem('orbita.shop.account')).toBeNull();
  });

  it('logs out and leaves an empty cart', () => {
    const state = TestBed.inject(ShopAccountState);
    state.google('credenziale').subscribe();
    http
      .expectOne((r) => r.url.endsWith('/shop/account/google'))
      .flush({ ...SESSION, cartToken: null });
    localStorage.setItem('orbita.shop.cart', 'cart-1');
    state.logout();
    http.expectOne((r) => r.url.endsWith('/shop/account/logout')).flush(null);

    expect(state.account()).toBeNull();
    expect(localStorage.getItem('orbita.shop.cart')).toBeNull();
  });
});

describe('ShopAccountPage', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  /** Prova ad accedere con credenziali che il negozio non conosce. */
  function loginRefusedByShop() {
    const page = TestBed.createComponent(ShopAccountPage).componentInstance as unknown as {
      email: string;
      password: string;
      submit(): void;
      error(): string | null;
    };
    page.email = 'admin@negozio.it';
    page.password = 'segreta-123';
    page.submit();
    http
      .expectOne((r) => r.url.endsWith('/shop/account/login'))
      .flush(
        { code: 'SHOP_ACCOUNT_LOGIN_FAILED', detail: 'Email o password non corretti' },
        { status: 401, statusText: 'Unauthorized' },
      );
    return page;
  }

  it('opens the back office when the credentials belong to the staff', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const page = loginRefusedByShop();
    http.expectOne('/api/v1/auth/login').flush(tokenResponse({ permissions: [] }));

    expect(navigate).toHaveBeenCalled();
    expect(page.error()).toBeNull();
  });

  it('shows the answer of the shop when nobody knows the credentials', () => {
    const page = loginRefusedByShop();
    http
      .expectOne('/api/v1/auth/login')
      .flush({ detail: 'Altro' }, { status: 401, statusText: 'Unauthorized' });

    expect(page.error()).toBe('Email o password non corretti');
  });
});
