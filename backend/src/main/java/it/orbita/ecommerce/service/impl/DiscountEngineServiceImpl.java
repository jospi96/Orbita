package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.dao.DiscountCodeRepository;
import it.orbita.ecommerce.dao.DiscountRuleRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.entity.DiscountCode;
import it.orbita.ecommerce.entity.DiscountRule;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DiscountRuleKind;
import it.orbita.ecommerce.model.DiscountType;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.service.impl.CheckoutPricingServiceImpl.Item;
import it.orbita.shared.exception.BusinessRuleException;

/**
 * Calcola gli sconti di un carrello: prima le regole automatiche attive (si sommano), poi al massimo
 * un codice, applicato a quello che resta. Ogni importo si calcola sia nella valuta del carrello sia
 * in euro; soglie e importi fissi sono in euro. Lo sconto sui prodotti non supera il loro totale.
 */
@Service
class DiscountEngineServiceImpl {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final DiscountRuleRepository rules;
    private final DiscountCodeRepository codes;
    private final ShopOrderRepository orders;
    private final Clock clock;

    DiscountEngineServiceImpl(
            DiscountRuleRepository rules, DiscountCodeRepository codes, ShopOrderRepository orders, Clock clock) {
        this.rules = rules;
        this.codes = codes;
        this.orders = orders;
        this.clock = clock;
    }

    /** Importo nella valuta del carrello e in euro. */
    record Money(BigDecimal amount, BigDecimal eur) {

        static final Money ZERO = new Money(BigDecimal.ZERO, BigDecimal.ZERO);

        Money plus(Money other) {
            return new Money(amount.add(other.amount), eur.add(other.eur));
        }

        Money minus(Money other) {
            return new Money(amount.subtract(other.amount), eur.subtract(other.eur));
        }

        Money min(Money cap) {
            return new Money(amount.min(cap.amount), eur.min(cap.eur));
        }

        Money percent(BigDecimal percent) {
            return new Money(
                    amount.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP),
                    eur.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP));
        }

        boolean positive() {
            return amount.signum() > 0;
        }
    }

    /** Uno sconto applicato. */
    record Applied(String label, Money amount) {}

    /**
     * Risultato.
     *
     * @param code il codice applicato (in maiuscolo), se valido
     * @param codeError perche' il codice inserito non vale (solo nel riepilogo; alla conferma e' un errore)
     */
    record Discounts(
            List<Applied> lines,
            Money products,
            boolean freeShipping,
            @Nullable String code,
            @Nullable String codeError) {

        static final Discounts NONE = new Discounts(List.of(), Money.ZERO, false, null, null);
    }

    /**
     * @param email email del cliente, per i limiti per cliente (vuota nel riepilogo)
     * @param toCurrency converte un importo in euro nella valuta del carrello
     * @param strict alla conferma un codice non valido e' un errore
     */
    Discounts apply(
            List<Item> items,
            @Nullable String rawCode,
            @Nullable String email,
            UnaryOperator<BigDecimal> toCurrency,
            boolean strict) {
        Instant now = clock.instant();
        Money subtotal = items.stream()
                .map(item -> new Money(item.total(), item.totalEur()))
                .reduce(Money.ZERO, Money::plus);
        List<Applied> lines = new ArrayList<>();
        Money products = Money.ZERO;
        boolean freeShipping = false;
        for (DiscountRule rule : rules.findAllByOrderByPositionAscNameAsc()) {
            Optional<Money> ruleAmount = rule.isValidAt(now) ? ruleAmount(rule, items, toCurrency) : Optional.empty();
            if (ruleAmount.isEmpty()) {
                continue;
            }
            boolean ruleFreeShipping = rule.getType() == DiscountType.FREE_SHIPPING;
            freeShipping |= ruleFreeShipping;
            Money amount = ruleAmount.get().min(subtotal.minus(products));
            if (amount.positive()) {
                products = products.plus(amount);
                lines.add(new Applied(rule.getName(), amount));
            } else if (ruleFreeShipping) {
                lines.add(new Applied(rule.getName(), Money.ZERO));
            }
        }

        String code = normalize(rawCode);
        if (code == null) {
            return new Discounts(lines, products, freeShipping, null, null);
        }
        Optional<String> problem = codeProblem(code, subtotal, email, now);
        if (problem.isPresent()) {
            if (strict) {
                throw new BusinessRuleException(EcommerceErrorCode.INVALID_DISCOUNT_CODE, problem.get());
            }
            return new Discounts(lines, products, freeShipping, null, problem.get());
        }
        DiscountCode discount = codes.findByCode(code).orElseThrow();
        Money amount = Money.ZERO;
        if (discount.getType() == DiscountType.FREE_SHIPPING) {
            freeShipping = true;
        } else {
            amount = discount(discount.getType(), discount.getAmount(), subtotal.minus(products), toCurrency);
        }
        amount = amount.min(subtotal.minus(products));
        products = products.plus(amount);
        lines.add(new Applied("Codice " + code, amount));
        return new Discounts(lines, products, freeShipping, code, null);
    }

    /** Quanto toglie la regola sui prodotti che copre; vuoto se la regola non scatta. */
    private static Optional<Money> ruleAmount(
            DiscountRule rule, List<Item> items, UnaryOperator<BigDecimal> toCurrency) {
        List<Item> covered = items.stream()
                .filter(item -> rule.covers(
                        item.product().id(), new HashSet<>(item.product().categoryIds())))
                .toList();
        if (rule.getKind() == DiscountRuleKind.BUY_X_PAY_Y) {
            return Optional.of(buyXPayY(covered, rule.getBuyQuantity(), rule.getPayQuantity()));
        }
        Money eligible = covered.stream()
                .map(item -> new Money(item.total(), item.totalEur()))
                .reduce(Money.ZERO, Money::plus);
        if (!eligible.positive() || eligible.eur().compareTo(rule.getMinSubtotal()) < 0) {
            return Optional.empty();
        }
        return Optional.of(
                rule.getType() == DiscountType.FREE_SHIPPING
                        ? Money.ZERO
                        : discount(rule.getType(), rule.getAmount(), eligible, toCurrency));
    }

    private Optional<String> codeProblem(String code, Money subtotal, @Nullable String email, Instant now) {
        Optional<DiscountCode> found = codes.findByCode(code);
        if (found.isEmpty() || !found.get().isValidAt(now)) {
            return Optional.of("Il codice " + code + " non esiste o non e' piu' valido");
        }
        DiscountCode discount = found.get();
        if (discount.getMinSubtotal() != null && subtotal.eur().compareTo(discount.getMinSubtotal()) < 0) {
            return Optional.of("Il codice " + code + " vale da " + discount.getMinSubtotal() + " euro di spesa");
        }
        if (discount.getMaxUses() != null
                && orders.countByDiscountCodeAndStatusNot(code, OrderStatus.CANCELLED) >= discount.getMaxUses()) {
            return Optional.of("Il codice " + code + " e' esaurito");
        }
        if (email != null
                && discount.getMaxUsesPerCustomer() != null
                && orders.countByDiscountCodeAndCustomerEmailAndStatusNot(
                                code, email.trim().toLowerCase(Locale.ROOT), OrderStatus.CANCELLED)
                        >= discount.getMaxUsesPerCustomer()) {
            return Optional.of("Hai gia' usato il codice " + code);
        }
        return Optional.empty();
    }

    /** Ogni {@code buy} pezzi (dal piu' caro), gli ultimi {@code buy - pay} sono gratis. */
    private static Money buyXPayY(List<Item> covered, @Nullable Integer buy, @Nullable Integer pay) {
        if (buy == null || pay == null) {
            return Money.ZERO;
        }
        List<Money> units = new ArrayList<>();
        for (Item item : covered) {
            for (int i = 0; i < item.quantity(); i++) {
                units.add(new Money(item.unit(), item.unitEur()));
            }
        }
        units.sort(Comparator.comparing(Money::eur).reversed());
        Money free = Money.ZERO;
        for (int start = 0; start + buy <= units.size(); start += buy) {
            for (int i = start + pay; i < start + buy; i++) {
                free = free.plus(units.get(i));
            }
        }
        return free;
    }

    private static Money discount(
            @Nullable DiscountType type, @Nullable BigDecimal value, Money base, UnaryOperator<BigDecimal> toCurrency) {
        if (type == null || value == null || !base.positive()) {
            return Money.ZERO;
        }
        if (type == DiscountType.PERCENT) {
            return base.percent(value);
        }
        return new Money(toCurrency.apply(value), value).min(base);
    }

    static @Nullable String normalize(@Nullable String code) {
        return code == null || code.isBlank() ? null : code.trim().toUpperCase(Locale.ROOT);
    }
}
