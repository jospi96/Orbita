import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ShopNewsletterState } from './shop-newsletter.state';
import { ShopState } from './shop.state';

/** Iscrizione alla newsletter nel fondo pagina del negozio; vale dopo la conferma via email. */
@Component({
  selector: 'app-shop-newsletter',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (state.info().newsletter) {
      <section class="newsletter" aria-labelledby="newsletter-title">
        <strong id="newsletter-title">{{ shop.t('Newsletter') }}</strong>
        @if (sent()) {
          <p role="status">
            {{
              shop.t(
                "Controlla la tua email: per completare l'iscrizione apri il link che ti abbiamo mandato."
              )
            }}
          </p>
        } @else {
          <form (ngSubmit)="send()" #f="ngForm">
            <div class="line">
              <input
                name="newsletterEmail"
                type="email"
                required
                autocomplete="email"
                [attr.aria-label]="shop.t('La tua email')"
                [placeholder]="shop.t('La tua email')"
                [(ngModel)]="email"
              />
              <button class="btn btn--small" type="submit" [disabled]="busy() || !f.valid">
                {{ shop.t('Iscriviti') }}
              </button>
            </div>
            <label class="consent">
              <input name="newsletterConsent" type="checkbox" required [(ngModel)]="consent" />
              <span>{{
                shop.t(
                  'Voglio ricevere novità e offerte via email. Posso disiscrivermi quando voglio.'
                )
              }}</span>
            </label>
          </form>
        }
        @if (error(); as message) {
          <p role="alert">{{ message }}</p>
        }
      </section>
    }
  `,
  styles: `
    .newsletter {
      display: grid;
      gap: 0.6rem;
      max-width: 26rem;
    }
    p {
      margin: 0;
    }
    form {
      display: grid;
      gap: 0.6rem;
    }
    .line {
      display: flex;
      gap: 0.5rem;
    }
    .line input {
      flex: 1;
      min-width: 0;
    }
    .line .btn {
      min-height: 2.5rem;
      background: var(--color-surface);
      color: var(--color-text);
    }
    .consent {
      display: flex;
      gap: 0.5rem;
      align-items: flex-start;
      font-size: 0.85rem;
      line-height: 1.5;
    }
    .consent input {
      margin-top: 0.2rem;
    }
  `,
})
export class ShopNewsletter {
  protected readonly state = inject(ShopNewsletterState);
  protected readonly shop = inject(ShopState);

  protected readonly busy = signal(false);
  protected readonly sent = signal(false);
  protected readonly error = signal<string | null>(null);
  protected email = '';
  protected consent = false;

  constructor() {
    this.state.load();
  }

  protected send(): void {
    this.busy.set(true);
    this.error.set(null);
    this.state
      .subscribe({
        email: this.email,
        language: this.shop.language() ?? undefined,
        fromCheckout: false,
        consent: this.consent,
      })
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.sent.set(true);
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(this.shop.problem(e));
        },
      });
  }
}
