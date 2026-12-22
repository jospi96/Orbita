package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.dto.OrderArticle;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.OrderVat;
import it.orbita.ecommerce.model.OrderGap;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.service.VariantLookupService;

/** Righe, totali e IVA di un ordine di un marketplace, dai prezzi del canale o da quelli dell'operatore. */
@Service
class MarketplacePricingServiceImpl {

    private static final int MAX_CODE = 64;
    private static final int MAX_FOUND = 8;
    private static final int MAX_TITLE = 200;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final VariantLookupService variants;
    private final OrderVatServiceImpl vatRules;
    private final ShopSupportServiceImpl support;

    MarketplacePricingServiceImpl(
            VariantLookupService variants, OrderVatServiceImpl vatRules, ShopSupportServiceImpl support) {
        this.variants = variants;
        this.vatRules = vatRules;
        this.support = support;
    }

    /**
     * Articolo venduto.
     *
     * @param code codice sul canale, tenuto solo se il prodotto non e' in catalogo
     * @param unitPrice nullo se non si conosce
     * @param vatRate aliquota italiana di un articolo fuori catalogo; nulla se non si conosce
     */
    record Item(
            @Nullable UUID variantId,
            String code,
            String title,
            int quantity,
            @Nullable BigDecimal unitPrice,
            @Nullable BigDecimal vatRate) {}

    /** Importi oltre agli articoli; {@code discount} si toglie, gli altri si aggiungono. */
    record Extras(BigDecimal shipping, BigDecimal discount, BigDecimal fee) {

        static final Extras NONE = new Extras(ZERO, ZERO, ZERO);

        /** Quello che manca per arrivare al totale pagato e' uno sconto o un supplemento. */
        static Extras reconcile(BigDecimal articles, BigDecimal shipping, @Nullable BigDecimal total) {
            BigDecimal difference =
                    total == null ? ZERO : articles.add(shipping).subtract(total);
            if (difference.signum() <= 0) {
                return new Extras(cents(shipping), ZERO, cents(difference.negate()));
            }
            // Uno sconto piu' grande degli articoli e' uno sconto sulla spedizione.
            BigDecimal discount = difference.min(articles);
            return new Extras(cents(shipping.subtract(difference.subtract(discount))), cents(discount), ZERO);
        }
    }

    record Priced(List<OrderLine> lines, OrderTotals totals, List<OrderVat> vat, Set<OrderGap> gaps) {}

    static BigDecimal articles(List<Item> items) {
        return items.stream().map(MarketplacePricingServiceImpl::total).reduce(ZERO, BigDecimal::add);
    }

    List<OrderArticle> articles(String text) {
        return variants.search(text, 0, MAX_FOUND).items().stream()
                .map(variant -> new OrderArticle(
                        variant.id(),
                        variant.code(),
                        variant.title(),
                        variant.label(),
                        variant.price(),
                        variant.vatRate()))
                .toList();
    }

    /** L'IVA segue il paese di destinazione, come nel negozio; finche' manca un dato resta provvisoria. */
    Priced price(List<Item> items, Extras extras, String currency, @Nullable String country, @Nullable String vatId) {
        OrderVatServiceImpl.VatPolicy policy = vatRules.policy(country, vatId);
        Map<UUID, VariantSummary> catalog = catalog(items);
        Set<OrderGap> gaps = EnumSet.noneOf(OrderGap.class);
        List<OrderLine> lines = new ArrayList<>();
        for (Item item : items) {
            VariantSummary variant = item.variantId() == null ? null : catalog.get(item.variantId());
            if (item.unitPrice() == null) {
                gaps.add(OrderGap.PRICES);
            }
            if (variant == null && item.vatRate() == null) {
                gaps.add(OrderGap.PRODUCT);
            }
            lines.add(line(item, variant, policy));
        }
        BigDecimal subtotal = articles(items);
        BigDecimal accessories = extras.shipping().add(extras.fee());
        BigDecimal total = subtotal.subtract(extras.discount()).add(accessories);
        List<OrderVat> vat = OrderVatServiceImpl.split(
                lines.stream()
                        .map(line -> new OrderVatServiceImpl.Part(line.getVatRate(), line.getLineTotal()))
                        .toList(),
                extras.discount(),
                accessories,
                policy);
        OrderTotals totals = new OrderTotals(
                subtotal,
                extras.discount(),
                extras.shipping(),
                extras.fee(),
                total,
                vat.stream().map(OrderVat::getVat).reduce(ZERO, BigDecimal::add),
                support.toEuros(total, currency));
        return new Priced(lines, totals, vat, gaps);
    }

    private static OrderLine line(Item item, @Nullable VariantSummary variant, OrderVatServiceImpl.VatPolicy policy) {
        BigDecimal unitPrice = item.unitPrice() == null ? ZERO : cents(item.unitPrice());
        if (variant == null) {
            return new OrderLine(
                    null,
                    "",
                    cut(item.code(), MAX_CODE),
                    cut(item.title(), MAX_TITLE),
                    null,
                    item.quantity(),
                    unitPrice,
                    total(item),
                    policy.rateFor(Objects.requireNonNullElse(item.vatRate(), BigDecimal.ZERO)));
        }
        return new OrderLine(
                variant.id(),
                variant.productCode(),
                variant.code(),
                cut(variant.title(), MAX_TITLE),
                variant.label().isEmpty() ? null : cut(variant.label(), MAX_TITLE),
                item.quantity(),
                unitPrice,
                total(item),
                policy.rateFor(variant.vatRate()));
    }

    private Map<UUID, VariantSummary> catalog(List<Item> items) {
        List<UUID> ids = items.stream()
                .map(Item::variantId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return ids.isEmpty()
                ? Map.of()
                : variants.find(ids).stream().collect(Collectors.toMap(VariantSummary::id, Function.identity()));
    }

    private static BigDecimal total(Item item) {
        return item.unitPrice() == null ? ZERO : cents(item.unitPrice()).multiply(BigDecimal.valueOf(item.quantity()));
    }

    private static BigDecimal cents(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    static String cut(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }
}
