package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.dao.VatRuleRepository;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.OrderVat;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.VatRule;
import it.orbita.ecommerce.model.VatTreatment;

/**
 * IVA di ordini e rimborsi. I prezzi comprendono l'IVA e il cliente paga sempre lo stesso totale: la
 * regola del paese cambia solo quanta parte del totale e' IVA.
 */
@Service
class OrderVatServiceImpl {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ITALIAN_STANDARD_RATE = BigDecimal.valueOf(22);
    private static final String HOME = "IT";
    private static final VatPolicy DOMESTIC = new VatPolicy(VatTreatment.DOMESTIC, null, null, null, null);

    private final VatRuleRepository rules;

    OrderVatServiceImpl(VatRuleRepository rules) {
        this.rules = rules;
    }

    /** Regola valida per un ordine. */
    record VatPolicy(
            VatTreatment treatment,
            @Nullable BigDecimal standardRate,
            @Nullable BigDecimal reducedRate,
            @Nullable String nature,
            @Nullable String note) {

        /** Aliquota da applicare a un prodotto con questa aliquota italiana. */
        BigDecimal rateFor(BigDecimal domestic) {
            BigDecimal rate = switch (treatment) {
                case DOMESTIC -> domestic;
                case EXEMPT -> BigDecimal.ZERO;
                case DESTINATION -> destinationRate(domestic);
            };
            return rate.setScale(2, RoundingMode.HALF_UP);
        }

        private BigDecimal destinationRate(BigDecimal domestic) {
            if (domestic.signum() == 0) {
                return domestic;
            }
            boolean reduced = domestic.compareTo(ITALIAN_STANDARD_RATE) < 0;
            return Objects.requireNonNull(reduced && reducedRate != null ? reducedRate : standardRate);
        }
    }

    /** Importo, IVA compresa, con la sua aliquota. */
    record Part(BigDecimal rate, BigDecimal gross) {}

    /**
     * @param country paese di destinazione; nullo (ritiro, prodotti virtuali senza indirizzo) = Italia
     * @param vatId partita IVA del cliente, se compra come azienda
     */
    VatPolicy policy(@Nullable String country, @Nullable String vatId) {
        if (country == null || country.equals(HOME)) {
            return DOMESTIC;
        }
        List<VatRule> all = rules.findAll();
        return all.stream()
                .filter(rule -> country.equals(rule.getCountry()))
                .findFirst()
                .or(() -> all.stream().filter(rule -> rule.getCountry() == null).findFirst())
                .map(rule -> isBusinessOf(country, vatId) ? business(rule) : consumer(rule))
                .orElse(DOMESTIC);
    }

    /** Divide per aliquota il totale: lo sconto in proporzione, spedizione e supplementi sull'aliquota piu' alta. */
    static List<OrderVat> split(List<Part> parts, BigDecimal discount, BigDecimal accessories, VatPolicy policy) {
        BigDecimal subtotal = parts.stream().map(Part::gross).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal factor = subtotal.signum() == 0
                ? BigDecimal.ONE
                : BigDecimal.ONE.subtract(discount.divide(subtotal, 10, RoundingMode.HALF_UP));
        TreeMap<BigDecimal, BigDecimal> grossByRate = new TreeMap<>();
        for (Part part : parts) {
            grossByRate.merge(part.rate(), part.gross().multiply(factor), BigDecimal::add);
        }
        if (accessories.signum() > 0) {
            BigDecimal top = grossByRate.isEmpty() ? policy.rateFor(BigDecimal.ZERO) : grossByRate.lastKey();
            grossByRate.merge(top, accessories, BigDecimal::add);
        }
        BigDecimal total = subtotal.subtract(discount).add(accessories);
        return roundTo(total, grossByRate).entrySet().stream()
                .map(e -> new OrderVat(
                        e.getKey(),
                        e.getValue(),
                        vatIncluded(e.getValue(), e.getKey()),
                        policy.treatment(),
                        policy.nature(),
                        policy.note()))
                .toList();
    }

    /** Ordini nati prima delle regole IVA: la divisione si ricava dalle righe. */
    static List<OrderVat> of(ShopOrder order) {
        if (!order.getVat().isEmpty()) {
            return order.getVat();
        }
        OrderTotals totals = order.getTotals();
        return split(
                order.getLines().stream()
                        .map(line -> new Part(line.getVatRate(), line.getLineTotal()))
                        .toList(),
                totals.getDiscount(),
                totals.getShipping().add(totals.getPaymentFee()),
                DOMESTIC);
    }

    /**
     * Divide un rimborso per aliquota. Un reso pesa sulle aliquote degli articoli resi, un rimborso
     * libero su tutto l'ordine; nessuna aliquota puo' superare quello che ne resta, cosi' rimborsato
     * tutto l'ordine i conti tornano al centesimo.
     */
    static List<OrderVat> splitRefund(
            ShopOrder order, BigDecimal amount, List<Part> returned, List<OrderVat> alreadyRefunded) {
        Map<BigDecimal, OrderVat> shares = new TreeMap<>();
        TreeMap<BigDecimal, BigDecimal> remaining = new TreeMap<>();
        for (OrderVat share : of(order)) {
            shares.put(share.getRate(), share);
            remaining.put(share.getRate(), share.getGross());
        }
        alreadyRefunded.forEach(
                done -> remaining.merge(done.getRate(), done.getGross().negate(), BigDecimal::add));
        TreeMap<BigDecimal, BigDecimal> weights = new TreeMap<>();
        returned.forEach(part -> weights.merge(part.rate(), part.gross(), BigDecimal::add));

        TreeMap<BigDecimal, BigDecimal> split = new TreeMap<>();
        BigDecimal left = weights.isEmpty() ? amount : amount.subtract(spread(amount, weights, remaining, split));
        spread(left, new TreeMap<>(remaining), remaining, split);
        return split.entrySet().stream()
                .filter(e -> e.getValue().signum() > 0)
                .map(e -> shares.get(e.getKey()).withAmounts(e.getValue(), vatIncluded(e.getValue(), e.getKey())))
                .toList();
    }

    /** Distribuisce l'importo secondo i pesi senza superare i residui, che aggiorna; restituisce quanto ha messo. */
    private static BigDecimal spread(
            BigDecimal amount,
            TreeMap<BigDecimal, BigDecimal> weights,
            Map<BigDecimal, BigDecimal> remaining,
            Map<BigDecimal, BigDecimal> split) {
        BigDecimal total = weights.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (amount.signum() <= 0 || total.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        weights.replaceAll((rate, weight) -> amount.multiply(weight).divide(total, 10, RoundingMode.HALF_UP));
        BigDecimal placed = BigDecimal.ZERO;
        for (Map.Entry<BigDecimal, BigDecimal> entry : roundTo(amount, weights).entrySet()) {
            BigDecimal share = entry.getValue().min(remaining.getOrDefault(entry.getKey(), BigDecimal.ZERO));
            split.merge(entry.getKey(), share, BigDecimal::add);
            remaining.merge(entry.getKey(), share.negate(), BigDecimal::add);
            placed = placed.add(share);
        }
        return placed;
    }

    /** Arrotonda al centesimo; la parte piu' grande assorbe la differenza, cosi' la somma e' {@code total}. */
    private static Map<BigDecimal, BigDecimal> roundTo(BigDecimal total, Map<BigDecimal, BigDecimal> amounts) {
        Map<BigDecimal, BigDecimal> rounded = new TreeMap<>();
        amounts.forEach((rate, amount) -> rounded.put(rate, amount.setScale(2, RoundingMode.HALF_UP)));
        BigDecimal difference = total.subtract(rounded.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        rounded.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .ifPresent(largest -> largest.setValue(largest.getValue().add(difference)));
        return rounded;
    }

    static BigDecimal vatIncluded(BigDecimal gross, BigDecimal rate) {
        return gross.multiply(rate).divide(HUNDRED.add(rate), 2, RoundingMode.HALF_UP);
    }

    /** La partita IVA deve essere del paese di destinazione, con il suo prefisso (EL per la Grecia). */
    private static boolean isBusinessOf(String country, @Nullable String vatId) {
        String prefix = country.equals("GR") ? "EL" : country;
        return vatId != null && vatId.replace(" ", "").toUpperCase(Locale.ROOT).startsWith(prefix);
    }

    private static VatPolicy consumer(VatRule rule) {
        VatRule.Consumer consumer = rule.getConsumer();
        return new VatPolicy(
                consumer.treatment(),
                consumer.standardRate(),
                consumer.reducedRate(),
                consumer.nature(),
                consumer.note());
    }

    private static VatPolicy business(VatRule rule) {
        VatRule.Business business = rule.getBusiness();
        return new VatPolicy(business.treatment(), null, null, business.nature(), business.note());
    }
}
