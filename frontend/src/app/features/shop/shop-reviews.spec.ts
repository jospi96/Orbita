import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { ShopCartRecoverPage } from './shop-cart-recover';
import { ShopNewsletter } from './shop-newsletter';
import { ShopOrderReviews } from './shop-order-reviews';
import { ShopPreferencesPage } from './shop-preferences';
import { ShopState } from './shop.state';

const element = (fixture: ComponentFixture<unknown>) => fixture.nativeElement as HTMLElement;

const button = (fixture: ComponentFixture<unknown>, label: string) =>
  [...element(fixture).querySelectorAll('button')].find((b) => b.textContent!.includes(label))!;

function type(input: HTMLInputElement | HTMLTextAreaElement, value: string): void {
  input.value = value;
  input.dispatchEvent(new Event('input'));
}

describe('Recensioni, newsletter e carrello ripreso nel negozio', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('chi ha ricevuto l’ordine scrive una recensione', async () => {
    const item = { productCode: 'TSHIRT', title: 'Maglietta' };
    const fixture = TestBed.createComponent(ShopOrderReviews);
    fixture.componentRef.setInput('token', 'tok');
    fixture.detectChanges();
    const url = '/api/v1/shop/orders/tok/reviews';
    http.expectOne(url).flush({ open: true, moderated: true, author: 'Anna R.', items: [item] });
    fixture.detectChanges();
    button(fixture, 'Scrivi una recensione').click();
    fixture.detectChanges();
    await fixture.whenStable();
    type(element(fixture).querySelector('textarea')!, 'Morbida');
    fixture.detectChanges();
    button(fixture, 'Pubblica').click();
    const request = http.expectOne(url);
    expect(request.request.body).toMatchObject({
      productCode: 'TSHIRT',
      rating: 5,
      body: 'Morbida',
      author: 'Anna R.',
    });
    request.flush({
      open: true,
      moderated: true,
      author: 'Anna R.',
      items: [{ ...item, rating: 5, status: 'PENDING' }],
    });
    fixture.detectChanges();
    expect(element(fixture).textContent).toContain('sarà visibile dopo un controllo');
  });

  it('la newsletter si chiede solo con il consenso e poi si conferma via email', async () => {
    const fixture = TestBed.createComponent(ShopNewsletter);
    fixture.detectChanges();
    expect(element(fixture).querySelector('form')).toBeNull();
    http.expectOne('/api/v1/shop/newsletter').flush({ newsletter: true, cartReminders: false });
    fixture.detectChanges();
    await fixture.whenStable();
    type(element(fixture).querySelector('input[type=email]')!, 'anna@example.com');
    fixture.detectChanges();
    expect(button(fixture, 'Iscriviti').disabled).toBe(true);
    element(fixture).querySelector<HTMLInputElement>('input[type=checkbox]')!.click();
    fixture.detectChanges();
    button(fixture, 'Iscriviti').click();
    const request = http.expectOne('/api/v1/shop/newsletter');
    expect(request.request.body).toMatchObject({ email: 'anna@example.com', consent: true });
    request.flush(null);
    fixture.detectChanges();
    expect(element(fixture).textContent).toContain('Controlla la tua email');
  });

  it('dal link nelle email si rinuncia a tutto', () => {
    const fixture = TestBed.createComponent(ShopPreferencesPage);
    fixture.componentRef.setInput('token', 'tok');
    fixture.detectChanges();
    const url = '/api/v1/shop/newsletter/contacts/tok';
    http
      .expectOne(url)
      .flush({ email: 'an***@example.com', newsletter: 'SUBSCRIBED', cartReminders: true });
    fixture.detectChanges();
    button(fixture, 'Non voglio più email').click();
    const request = http.expectOne(url);
    expect(request.request.body).toEqual({ newsletter: false, cartReminders: false });
    request.flush({ email: 'an***@example.com', newsletter: 'UNSUBSCRIBED', cartReminders: false });
    fixture.detectChanges();
    expect(element(fixture).textContent).toContain('Preferenze salvate');
  });

  it('il promemoria riapre il carrello e ricorda il codice sconto', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(ShopCartRecoverPage);
    fixture.componentRef.setInput('token', 'carrello');
    fixture.componentRef.setInput('code', 'TORNA10');
    fixture.detectChanges();
    http.expectOne('/api/v1/shop/carts/carrello');
    expect(localStorage.getItem('orbita.shop.cart')).toBe('carrello');
    expect(TestBed.inject(ShopState).savedCode()).toBe('TORNA10');
    expect(navigate).toHaveBeenCalledWith(['/shop', 'cart'], { replaceUrl: true });
  });
});
