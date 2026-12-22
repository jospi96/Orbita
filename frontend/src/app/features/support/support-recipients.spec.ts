import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SupportRecipients } from './support-recipients';

describe('SupportRecipients', () => {
  it("prova l'assistente e dice cosa non va", async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(SupportRecipients);
    const page = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
    http
      .expectOne((r) => r.url.endsWith('/support/settings'))
      .flush({ email: null, recipients: [], assistantAvailable: true, assistantEnabled: true });
    await fixture.whenStable();

    const check = async (problem: string | null) => {
      [...page.querySelectorAll('button')].find((b) => b.textContent?.includes('Prova'))!.click();
      http.expectOne((r) => r.url.endsWith('/settings/assistant-check')).flush({ problem });
      await fixture.whenStable();
    };
    await check('Il servizio non accetta la chiave (errore 401).');
    expect(page.querySelector('[role=alert]')?.textContent).toContain('non accetta la chiave');
    await check(null);
    expect(page.querySelector('[role=status]')?.textContent).toContain('risponde');
    http.verify();
  });
});
