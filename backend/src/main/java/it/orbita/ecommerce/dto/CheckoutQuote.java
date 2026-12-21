package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Riepilogo del checkout nella valuta del carrello, IVA inclusa.
 *
 * @param shippingRateId tariffa usata nel totale: quella scelta o, se non e' valida, la piu' economica
 * @param discounts sconti applicati: regole automatiche e codice
 * @param discountCode il codice applicato, se valido
 * @param discountError perche' il codice inserito non vale
 * @param extraShipmentsCharge quanto costano in piu' le spedizioni divise (zero se non si pagano)
 */
public record CheckoutQuote(
        List<ShippingOption> shippingOptions,
        @Nullable UUID shippingRateId,
        int shipments,
        ShopPrice extraShipmentsCharge,
        ShopPrice subtotal,
        List<DiscountLine> discounts,
        ShopPrice discountTotal,
        @Nullable String discountCode,
        @Nullable String discountError,
        ShopPrice shipping,
        ShopPrice paymentFee,
        ShopPrice total,
        ShopPrice vatTotal,
        List<VatLine> vat) {}
