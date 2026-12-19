import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AdminPage } from './admin-page';

describe('AdminPage', () => {
  it('shows a message when the salons cannot be loaded', async () => {
    TestBed.configureTestingModule({
      imports: [AdminPage],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(AdminPage);
    await fixture.whenStable();

    TestBed.inject(HttpTestingController)
      .expectOne('/api/v1/platform/tenants')
      .flush({ detail: 'Servizio non disponibile' }, { status: 503, statusText: 'Unavailable' });
    await fixture.whenStable();

    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('app-alert')?.textContent).toContain('Servizio non disponibile');
    expect(page.querySelectorAll('option').length).toBe(0);
  });
});
