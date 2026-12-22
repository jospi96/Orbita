import { ChangeDetectionStrategy, Component, inject, input, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { ShopState } from './shop.state';

/** Link nel promemoria del carrello: lo riapre, anche su un altro dispositivo, con il suo codice sconto. */
@Component({
  selector: 'app-shop-cart-recover',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<p role="status">{{ shop.t('Riapro il tuo carrello…') }}</p>`,
})
export class ShopCartRecoverPage implements OnInit {
  protected readonly shop = inject(ShopState);
  private readonly router = inject(Router);

  readonly token = input.required<string>();
  readonly code = input<string>();

  ngOnInit(): void {
    this.shop.rememberCode(this.code() ?? null);
    this.shop.useCart(this.token());
    void this.router.navigate([this.shop.base, 'cart'], { replaceUrl: true });
  }
}
