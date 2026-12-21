/**
 * Pagamenti online del negozio. I dati per pagare (client secret di Stripe, link di PayPal) arrivano
 * una volta sola alla conferma dell'ordine: si tengono nella sessione del browser per poter ricaricare
 * la pagina dell'ordine e riprovare finche' la merce e' prenotata.
 */

export const ONLINE_PAYMENT_METHODS = ['PAYMENT_STRIPE', 'PAYMENT_PAYPAL'];

const STORAGE_PREFIX = 'orbita.shop.payment.';

export type PaymentAction = Record<string, string>;

export function savePaymentAction(orderToken: string, action: PaymentAction): void {
  if (Object.keys(action).length) {
    sessionStorage.setItem(STORAGE_PREFIX + orderToken, JSON.stringify(action));
  }
}

export function loadPaymentAction(orderToken: string): PaymentAction | null {
  const raw = sessionStorage.getItem(STORAGE_PREFIX + orderToken);
  try {
    return raw ? (JSON.parse(raw) as PaymentAction) : null;
  } catch {
    return null;
  }
}

export function forgetPaymentAction(orderToken: string): void {
  sessionStorage.removeItem(STORAGE_PREFIX + orderToken);
}

/** La parte di Stripe.js che usiamo. */
export interface StripeElement {
  mount(target: HTMLElement): void;
  destroy(): void;
}

export interface StripeElements {
  create(type: 'payment'): StripeElement;
}

export interface Stripe {
  elements(options: { clientSecret: string; locale?: string }): StripeElements;
  confirmPayment(options: {
    elements: StripeElements;
    confirmParams: { return_url: string };
    redirect: 'if_required';
  }): Promise<{ error?: { message?: string } }>;
}

type StripeFactory = (publishableKey: string) => Stripe;

let stripeScript: Promise<StripeFactory> | null = null;

/** Carica Stripe.js dal sito di Stripe (va sempre caricato da li', mai copiato nel progetto). */
export function loadStripe(publishableKey: string): Promise<Stripe> {
  stripeScript ??= new Promise<StripeFactory>((resolve, reject) => {
    const script = document.createElement('script');
    script.src = 'https://js.stripe.com/v3/';
    script.async = true;
    script.onload = () => {
      const factory = (window as unknown as { Stripe?: StripeFactory }).Stripe;
      if (factory) {
        resolve(factory);
      } else {
        reject(new Error('Stripe non disponibile'));
      }
    };
    script.onerror = () => {
      stripeScript = null;
      reject(new Error('Non riesco a caricare Stripe'));
    };
    document.head.appendChild(script);
  });
  return stripeScript.then((factory) => factory(publishableKey));
}
