import { ChangeDetectionStrategy, Component, inject, input, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ContactPreferences } from '@core/api/generated/models';
import { NegozioOnlineNewsletterService } from '@core/api/generated/services';
import { problemMessage } from '@core/errors/problem-message';
import { Alert } from '@shared/ui/alert/alert';
import { ShopState } from './shop.state';

/** Pagina aperta dai link nelle email: conferma l'iscrizione e cambia cosa si riceve. */
@Component({
  selector: 'app-shop-preferences',
  imports: [FormsModule, RouterLink, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card stack box">
      <h1>{{ confirm() ? 'Iscrizione alla newsletter' : 'Le email che ricevi' }}</h1>
      @if (error(); as message) {
        <app-alert>{{ message }}</app-alert>
      }
      @if (preferences(); as p) {
        @if (confirm() && p.newsletter === 'SUBSCRIBED') {
          <app-alert tone="success">Iscrizione confermata: grazie!</app-alert>
        }
        <p class="muted">Preferenze di {{ p.email }}</p>
        <form class="stack" (ngSubmit)="save()">
          <label class="check"
            ><input name="newsletter" type="checkbox" [(ngModel)]="newsletter" /> Newsletter con
            novità e offerte</label
          >
          <label class="check"
            ><input name="cart" type="checkbox" [(ngModel)]="cartReminders" /> Promemoria se lascio
            un carrello a metà</label
          >
          @if (saved()) {
            <app-alert tone="success">Preferenze salvate.</app-alert>
          }
          <div class="actions">
            <button class="btn btn--primary" type="submit" [disabled]="busy()">Salva</button>
            <button class="btn btn--ghost" type="button" [disabled]="busy()" (click)="none()">
              Non voglio più email
            </button>
          </div>
        </form>
      }
      <p><a [routerLink]="[shop.base]">Vai al negozio</a></p>
    </div>
  `,
  styles: `
    .box {
      max-width: 32rem;
      margin: 0 auto;
    }
  `,
})
export class ShopPreferencesPage implements OnInit {
  protected readonly shop = inject(ShopState);
  private readonly api = inject(NegozioOnlineNewsletterService);

  /** Dalla rotta: segreto del contatto e se il link era quello di conferma. */
  readonly token = input.required<string>();
  readonly confirm = input(false);

  protected readonly preferences = signal<ContactPreferences | null>(null);
  protected readonly busy = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);
  protected newsletter = false;
  protected cartReminders = false;

  ngOnInit(): void {
    const token = this.token();
    const request = this.confirm()
      ? this.api.publicNewsletterConfirm({ token })
      : this.api.publicNewsletterPreferences({ token });
    request.subscribe({
      next: (preferences) => this.show(preferences),
      error: () => this.error.set('Questo link non è più valido.'),
    });
  }

  protected none(): void {
    this.newsletter = false;
    this.cartReminders = false;
    this.save();
  }

  protected save(): void {
    this.busy.set(true);
    this.saved.set(false);
    this.error.set(null);
    this.api
      .publicNewsletterUpdatePreferences({
        token: this.token(),
        body: { newsletter: this.newsletter, cartReminders: this.cartReminders },
      })
      .subscribe({
        next: (preferences) => {
          this.busy.set(false);
          this.saved.set(true);
          this.show(preferences);
        },
        error: (e: unknown) => {
          this.busy.set(false);
          this.error.set(problemMessage(e));
        },
      });
  }

  private show(preferences: ContactPreferences): void {
    this.preferences.set(preferences);
    this.newsletter = preferences.newsletter === 'SUBSCRIBED';
    this.cartReminders = preferences.cartReminders;
  }
}
