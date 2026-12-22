package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.dao.PickupPointRepository;
import it.orbita.ecommerce.dao.ShippingZoneRepository;
import it.orbita.ecommerce.dto.ShippingOption;
import it.orbita.ecommerce.dto.ShopPrice;
import it.orbita.ecommerce.dto.VatLine;
import it.orbita.ecommerce.entity.Cart;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.PickupPoint;
import it.orbita.ecommerce.entity.ShippingRate;
import it.orbita.ecommerce.entity.ShippingZone;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.payment.PaymentMethod;
import it.orbita.extension.service.ExtensionService;
import it.orbita.inventory.dto.ReservationResponse;
import it.orbita.product.dto.PublicOption;
import it.orbita.product.dto.PublicProduct;
import it.orbita.product.dto.PublicVariant;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.PublicCatalogService;
import it.orbita.shared.exception.BusinessRuleException;

/**
 * Conti del checkout. Le tariffe sono in euro e si convertono nella valuta del carrello come i
 * prezzi; la soglia di gratuita' e le tariffe a importo guardano il totale dei prodotti in euro.
 * Spedizione e supplementi prendono l'aliquota IVA piu' alta tra le righe (regola da confermare in E7).
 */
@Service
class CheckoutPricingServiceImpl {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ShopSupportServiceImpl support;
    private final PublicCatalogService catalog;
    private final ShippingZoneRepository zones;
    private final PickupPointRepository pickupPoints;
    private final ExtensionService extensions;
    private final List<PaymentMethod> paymentMethods;
    private final DiscountEngineServiceImpl discountEngine;

    CheckoutPricingServiceImpl(
            ShopSupportServiceImpl support,
            PublicCatalogService catalog,
            ShippingZoneRepository zones,
            PickupPointRepository pickupPoints,
            ExtensionService extensions,
            List<PaymentMethod> paymentMethods,
            DiscountEngineServiceImpl discountEngine) {
        this.discountEngine = discountEngine;
        this.support = support;
        this.catalog = catalog;
        this.zones = zones;
        this.pickupPoints = pickupPoints;
        this.extensions = extensions;
        this.paymentMethods = paymentMethods.stream()
                .sorted(Comparator.comparing(PaymentMethod::displayName))
                .toList();
    }

    /** Riga del carrello con il prodotto e i prezzi di oggi (nella valuta del carrello e in euro). */
    record Item(PublicProduct product, PublicVariant variant, int quantity, BigDecimal unit, BigDecimal unitEur) {

        BigDecimal total() {
            return unit.multiply(BigDecimal.valueOf(quantity));
        }

        BigDecimal totalEur() {
            return unitEur.multiply(BigDecimal.valueOf(quantity));
        }

        boolean physical() {
            return product.type() == ProductType.PHYSICAL;
        }

        int weight() {
            Integer grams = variant.weightGrams();
            return physical() && grams != null ? grams * quantity : 0;
        }

        OrderLine toLine() {
            String label = variant.options().stream().map(PublicOption::value).collect(Collectors.joining(" / "));
            return new OrderLine(
                    variant.id(),
                    product.code(),
                    variant.code(),
                    product.title(),
                    label.isEmpty() ? null : label,
                    quantity,
                    unit,
                    total(),
                    product.vatRate());
        }
    }

    /** Scelte del cliente. */
    record Choice(
            DeliveryMethod delivery,
            @Nullable String country,
            @Nullable UUID rateId,
            @Nullable UUID pickupPointId,
            @Nullable String paymentMethod,
            @Nullable String discountCode,
            @Nullable String email) {}

    /** Risultato dei conti, importi nella valuta del carrello salvo {@code totalEur}. */
    record Pricing(
            Delivery delivery,
            @Nullable PaymentMethod payment,
            DiscountEngineServiceImpl.Discounts discounts,
            BigDecimal subtotal,
            BigDecimal discount,
            BigDecimal shipping,
            BigDecimal extraShipments,
            BigDecimal paymentFee,
            BigDecimal total,
            BigDecimal vatTotal,
            List<VatLine> vat,
            BigDecimal totalEur) {}

    /** Consegna calcolata: tariffe possibili, tariffa o punto scelto, costo in euro. */
    record Delivery(
            DeliveryMethod method,
            List<ShippingOption> options,
            @Nullable ShippingRate rate,
            @Nullable PickupPoint pickupPoint,
            int shipments,
            BigDecimal costEur,
            BigDecimal extraEur) {}

    List<Item> items(Cart cart) {
        List<Item> items = new ArrayList<>();
        cart.getLines().forEach((variantId, quantity) -> {
            PublicProduct product = catalog.findByVariant(variantId, cart.getLanguage())
                    .orElseThrow(() -> new BusinessRuleException(
                            EcommerceErrorCode.PRODUCT_NOT_AVAILABLE,
                            "Un articolo del carrello non e' piu' in vendita: toglilo per continuare"));
            PublicVariant variant = product.variants().stream()
                    .filter(v -> v.id().equals(variantId))
                    .findFirst()
                    .orElseThrow();
            items.add(new Item(
                    product,
                    variant,
                    quantity,
                    support.price(variant, cart.getCurrency()).amount(),
                    variant.price()));
        });
        return items;
    }

    static boolean needsDelivery(List<Item> items) {
        return items.stream().anyMatch(Item::physical);
    }

    List<ShippingZone> activeZones() {
        return zones.findAllByOrderByPositionAscNameAsc().stream()
                .filter(ShippingZone::isActive)
                .toList();
    }

    List<PickupPoint> activePickupPoints() {
        return pickupPoints.findAllByOrderByPositionAscNameAsc().stream()
                .filter(PickupPoint::isActive)
                .toList();
    }

    /** Metodi di pagamento attivi per l'azienda, con la loro configurazione. */
    Map<PaymentMethod, Map<String, String>> activePayments() {
        Map<PaymentMethod, Map<String, String>> active = new java.util.LinkedHashMap<>();
        for (PaymentMethod method : paymentMethods) {
            extensions.configuration(method.code()).ifPresent(config -> active.put(method, config));
        }
        return active;
    }

    Map<String, String> configuration(PaymentMethod method) {
        return extensions.configuration(method.code()).orElse(Map.of());
    }

    /**
     * Calcola spedizione, supplementi, totale e IVA. In modo {@code strict} (conferma dell'ordine)
     * ogni scelta mancante o non valida e' un errore; nel riepilogo si usa la scelta migliore possibile.
     */
    Pricing price(Cart cart, List<Item> items, ReservationResponse reservation, Choice choice, boolean strict) {
        String currency = cart.getCurrency();
        BigDecimal subtotal = items.stream().map(Item::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        DiscountEngineServiceImpl.Discounts discounts = discountEngine.apply(
                items, choice.discountCode(), choice.email(), euros -> convert(euros, currency), strict);
        BigDecimal discount = discounts.products().amount();
        // Soglie di gratuita' e tariffe a importo guardano i prodotti gia' scontati.
        BigDecimal subtotalEur = items.stream()
                .map(Item::totalEur)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .subtract(discounts.products().eur());
        DeliveryMethod method = needsDelivery(items) ? choice.delivery() : DeliveryMethod.NONE;
        Delivery delivery = switch (method) {
            case SHIPPING ->
                freeShipping(
                        shipping(items, reservation, choice, subtotalEur, currency, strict), discounts.freeShipping());
            case PICKUP -> pickup(choice, strict);
            case NONE -> new Delivery(method, List.of(), null, null, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        };

        PaymentMethod payment = null;
        BigDecimal feeEur = BigDecimal.ZERO;
        if (choice.paymentMethod() != null) {
            Optional<Map.Entry<PaymentMethod, Map<String, String>>> found = activePayments().entrySet().stream()
                    .filter(e -> e.getKey().code().equals(choice.paymentMethod())
                            && e.getKey().supports(method))
                    .findFirst();
            if (found.isPresent()) {
                payment = found.get().getKey();
                feeEur = payment.fee(found.get().getValue());
            }
        }
        if (payment == null && strict) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.PAYMENT_NOT_AVAILABLE, "Il metodo di pagamento scelto non e' disponibile");
        }

        BigDecimal shipping = convert(delivery.costEur(), currency);
        BigDecimal fee = convert(feeEur, currency);
        List<VatLine> vat = vat(items, discount, shipping.add(fee));
        return new Pricing(
                delivery,
                payment,
                discounts,
                subtotal,
                discount,
                shipping,
                convert(delivery.extraEur(), currency),
                fee,
                subtotal.subtract(discount).add(shipping).add(fee),
                vat.stream().map(VatLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add),
                vat,
                subtotalEur.add(delivery.costEur()).add(feeEur).setScale(2, RoundingMode.HALF_UP));
    }

    private Delivery shipping(
            List<Item> items,
            ReservationResponse reservation,
            Choice choice,
            BigDecimal subtotalEur,
            String currency,
            boolean strict) {
        int shipments = Math.max(reservation.shipments(), 1);
        int multiplier = reservation.chargeSplitShipments() ? shipments : 1;
        int weight = items.stream().mapToInt(Item::weight).sum();
        List<ShippingRate> rates = ratesFor(choice.country(), weight, subtotalEur, strict);
        List<ShippingOption> options = rates.stream()
                .map(r -> new ShippingOption(
                        r.getId(),
                        r.getName(),
                        support.price(r.priceFor(subtotalEur).multiply(BigDecimal.valueOf(multiplier)), currency)))
                .toList();
        ShippingRate rate = rates.stream()
                .filter(r -> r.getId().equals(choice.rateId()))
                .findFirst()
                .orElse(null);
        if (rate == null && strict) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.SHIPPING_NOT_AVAILABLE, "Scegli una tariffa di spedizione valida");
        }
        if (rate == null) {
            rate = rates.stream()
                    .min(Comparator.comparing(r -> r.priceFor(subtotalEur)))
                    .orElse(null);
        }
        BigDecimal single = rate == null ? BigDecimal.ZERO : rate.priceFor(subtotalEur);
        return new Delivery(
                DeliveryMethod.SHIPPING,
                options,
                rate,
                null,
                shipments,
                single.multiply(BigDecimal.valueOf(multiplier)),
                single.multiply(BigDecimal.valueOf(multiplier - 1L)));
    }

    /** Con la spedizione gratuita le tariffe restano visibili ma costano zero. */
    private Delivery freeShipping(Delivery delivery, boolean free) {
        if (!free) {
            return delivery;
        }
        return new Delivery(
                delivery.method(),
                delivery.options().stream()
                        .map(o -> new ShippingOption(
                                o.rateId(),
                                o.name(),
                                new ShopPrice(BigDecimal.ZERO, o.price().currency())))
                        .toList(),
                delivery.rate(),
                null,
                delivery.shipments(),
                BigDecimal.ZERO,
                BigDecimal.ZERO);
    }

    private Delivery pickup(Choice choice, boolean strict) {
        PickupPoint point = activePickupPoints().stream()
                .filter(p -> p.getId().equals(choice.pickupPointId()))
                .findFirst()
                .orElse(null);
        if (point == null && strict) {
            throw new BusinessRuleException(EcommerceErrorCode.PICKUP_NOT_AVAILABLE, "Scegli un punto di ritiro");
        }
        return new Delivery(
                DeliveryMethod.PICKUP,
                List.of(),
                null,
                point,
                1,
                point == null ? BigDecimal.ZERO : point.getFee(),
                BigDecimal.ZERO);
    }

    /** Tariffe valide per il paese: prima le zone che lo elencano, poi quella "tutti gli altri paesi". */
    private List<ShippingRate> ratesFor(@Nullable String country, int weight, BigDecimal subtotalEur, boolean strict) {
        if (country == null) {
            if (strict) {
                throw new BusinessRuleException(EcommerceErrorCode.INVALID_ADDRESS, "Manca il paese di spedizione");
            }
            return List.of();
        }
        List<ShippingZone> active = activeZones();
        List<ShippingRate> rates = active.stream()
                .filter(z -> !z.isAllOtherCountries() && z.covers(country))
                .findFirst()
                .or(() -> active.stream()
                        .filter(ShippingZone::isAllOtherCountries)
                        .findFirst())
                .map(z -> z.getRates().stream()
                        .filter(r -> r.applies(weight, subtotalEur))
                        .toList())
                .orElse(List.of());
        if (rates.isEmpty() && strict) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.SHIPPING_NOT_AVAILABLE, "Non spediamo in questo paese o con questo ordine");
        }
        return rates;
    }

    /**
     * IVA scorporata: ogni riga con la sua aliquota (lo sconto sui prodotti si ripartisce in proporzione),
     * spedizione e supplementi con la piu' alta.
     */
    private static List<VatLine> vat(List<Item> items, BigDecimal discount, BigDecimal accessories) {
        BigDecimal subtotal = items.stream().map(Item::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal factor = subtotal.signum() == 0
                ? BigDecimal.ONE
                : BigDecimal.ONE.subtract(discount.divide(subtotal, 10, RoundingMode.HALF_UP));
        Map<BigDecimal, BigDecimal> grossByRate = new TreeMap<>();
        for (Item item : items) {
            grossByRate.merge(
                    item.product().vatRate().stripTrailingZeros(), item.total().multiply(factor), BigDecimal::add);
        }
        if (accessories.signum() > 0) {
            BigDecimal top = items.stream()
                    .map(item -> item.product().vatRate().stripTrailingZeros())
                    .max(Comparator.naturalOrder())
                    .orElse(BigDecimal.ZERO);
            grossByRate.merge(top, accessories, BigDecimal::add);
        }
        return grossByRate.entrySet().stream()
                .filter(e -> e.getKey().signum() > 0)
                .map(e -> new VatLine(e.getKey(), vatIncluded(e.getValue(), e.getKey())))
                .toList();
    }

    static BigDecimal vatIncluded(BigDecimal gross, BigDecimal rate) {
        return gross.multiply(rate).divide(HUNDRED.add(rate), 2, RoundingMode.HALF_UP);
    }

    BigDecimal convert(BigDecimal euros, String currency) {
        return euros.signum() == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY)
                : support.price(euros, currency).amount();
    }
}
