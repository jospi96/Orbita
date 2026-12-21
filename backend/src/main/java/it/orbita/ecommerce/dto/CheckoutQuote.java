package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Riepilogo del checkout nella valuta del carrello, IVA inclusa.
 *
 * @param shippingRateId tariffa usata nel totale: quella scelta o, se non e' valida, la piu' economica
 * @param extraShipmentsCharge quanto costano in piu' le spedizioni divise (zero se non si pagano)
 */
public record CheckoutQuote(
        List<ShippingOption> shippingOptions,
        @Nullable UUID shippingRateId,
        int shipments,
        ShopPrice extraShipmentsCharge,
        ShopPrice subtotal,
        ShopPrice shipping,
        ShopPrice paymentFee,
        ShopPrice total,
        ShopPrice vatTotal,
        List<VatLine> vat) {}
