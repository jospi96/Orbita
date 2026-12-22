import { inject, Injectable, signal } from '@angular/core';
import { NewsletterInfo, NewsletterSubscribeRequest } from '@core/api/generated/models';
import { NegozioOnlineNewsletterService } from '@core/api/generated/services';
import { Observable } from 'rxjs';

const NOTHING: NewsletterInfo = { newsletter: false, cartReminders: false };

/** Cosa offre il negozio sulle email: newsletter e promemoria del carrello. Si chiede una volta sola. */
@Injectable({ providedIn: 'root' })
export class ShopNewsletterState {
  private readonly api = inject(NegozioOnlineNewsletterService);
  private asked = false;

  readonly info = signal<NewsletterInfo>(NOTHING);

  load(): void {
    if (this.asked) {
      return;
    }
    this.asked = true;
    // Se non risponde il negozio funziona lo stesso, senza il modulo di iscrizione.
    this.api.publicNewsletterInfo().subscribe({
      next: (info) => this.info.set(info),
      error: () => (this.asked = false),
    });
  }

  subscribe(body: NewsletterSubscribeRequest): Observable<void> {
    return this.api.publicNewsletterSubscribe({ body });
  }
}
