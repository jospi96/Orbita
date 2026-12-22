import { InvoiceRequest, PlaceOrderRequest } from '@core/api/generated/models';

/** Dati di chi compra, comuni al checkout e all'acquisto di un preventivo. */
export type Delivery = PlaceOrderRequest['deliveryMethod'];

export interface Address {
  line: string;
  postalCode: string;
  city: string;
  province: string;
  country: string;
}

export interface InvoiceForm {
  name: string;
  taxCode: string;
  vatId: string;
  sdiCode: string;
  pec: string;
}

export const emptyAddress = (): Address => ({
  line: '',
  postalCode: '',
  city: '',
  province: '',
  country: 'IT',
});

export const emptyInvoice = (): InvoiceForm => ({
  name: '',
  taxCode: '',
  vatId: '',
  sdiCode: '',
  pec: '',
});

/** L'indirizzo di fatturazione si manda solo quando non c'è quello di spedizione. */
export function invoiceBody(
  invoice: InvoiceForm,
  billing: Address,
  delivery: Delivery,
): InvoiceRequest {
  return {
    name: invoice.name,
    taxCode: invoice.taxCode || undefined,
    vatId: invoice.vatId || undefined,
    sdiCode: invoice.sdiCode || undefined,
    pec: invoice.pec || undefined,
    address:
      delivery === 'SHIPPING'
        ? undefined
        : {
            ...billing,
            province: billing.province || null,
            country: billing.country.toUpperCase(),
          },
  };
}

/** Paese che decide l'IVA: quello di spedizione o, per i prodotti virtuali, di fatturazione. */
export function vatCountry(
  delivery: Delivery,
  shipping: string,
  billing: string | null,
): string | undefined {
  if (delivery === 'SHIPPING') {
    return shipping;
  }
  const code = (billing ?? '').toUpperCase();
  return delivery === 'NONE' && /^[A-Z]{2}$/.test(code) ? code : undefined;
}

export function countryName(code: string, language: string | null): string {
  try {
    return new Intl.DisplayNames([language ?? 'it'], { type: 'region' }).of(code) ?? code;
  } catch {
    return code;
  }
}
