import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { tokenResponse } from '@core/testing/fixtures';
import { LoginPage } from './login-page';

describe('LoginPage', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      imports: [LoginPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  async function submit(): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(LoginPage);
    const page = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
    for (const [selector, value] of [
      ['input[name=email]', 'anna@salone.it'],
      ['input[name=password]', 'segreta-123'],
    ]) {
      const input = page.querySelector<HTMLInputElement>(selector)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    }
    await fixture.whenStable();
    page.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
    return page;
  }

  it('shows a plain message for wrong credentials', async () => {
    const page = await submit();
    http
      .expectOne('/api/v1/auth/login')
      .flush(
        { code: 'IDENTITY_INVALID_CREDENTIALS', detail: 'Credenziali non valide' },
        { status: 401, statusText: 'Unauthorized' },
      );
    TestBed.tick();
    expect(page.querySelector('app-alert')?.textContent).toContain('Email o password non corretti');
  });

  it('opens the agenda after login', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    await submit();
    http.expectOne('/api/v1/auth/login').flush(tokenResponse());
    expect(navigate).toHaveBeenCalledWith('/agenda');
  });
});
