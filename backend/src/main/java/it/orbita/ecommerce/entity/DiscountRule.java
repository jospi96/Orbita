package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.DiscountRuleKind;
import it.orbita.ecommerce.model.DiscountType;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Sconto automatico, senza codice. Vale per i prodotti e le categorie indicate (per tutto il
 * catalogo se non ne indica). Le regole attive si sommano tra loro e con un codice sconto.
 */
@Entity
@Table(name = "shop_discount_rule")
public class DiscountRule extends TenantScopedEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DiscountRuleKind kind;

    /** Per la spesa minima: che cosa toglie. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private @Nullable DiscountType type;

    @Column(precision = 12, scale = 2)
    private @Nullable BigDecimal amount;

    @Column(name = "min_subtotal", precision = 12, scale = 2)
    private @Nullable BigDecimal minSubtotal;

    @Column(name = "buy_quantity")
    private @Nullable Integer buyQuantity;

    @Column(name = "pay_quantity")
    private @Nullable Integer payQuantity;

    @Column(name = "starts_at")
    private @Nullable Instant startsAt;

    @Column(name = "ends_at")
    private @Nullable Instant endsAt;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_discount_rule_product", joinColumns = @JoinColumn(name = "rule_id"))
    @Column(name = "product_id", nullable = false)
    private Set<UUID> productIds = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_discount_rule_category", joinColumns = @JoinColumn(name = "rule_id"))
    @Column(name = "category_id", nullable = false)
    private Set<UUID> categoryIds = new LinkedHashSet<>();

    protected DiscountRule() {}

    public DiscountRule(Values values) {
        update(values);
    }

    /** Dati modificabili di una regola. */
    public record Values(
            String name,
            DiscountRuleKind kind,
            @Nullable DiscountType type,
            @Nullable BigDecimal amount,
            @Nullable BigDecimal minSubtotal,
            @Nullable Integer buyQuantity,
            @Nullable Integer payQuantity,
            Set<UUID> productIds,
            Set<UUID> categoryIds,
            @Nullable Instant startsAt,
            @Nullable Instant endsAt,
            int position,
            boolean active) {}

    public void update(Values v) {
        Objects.requireNonNull(v.kind(), "kind");
        if (v.kind() == DiscountRuleKind.SPEND_THRESHOLD) {
            checkThreshold(v);
        } else {
            checkBuyXPayY(v);
        }
        DiscountAmounts.checkWindow(v.startsAt(), v.endsAt());
        boolean threshold = v.kind() == DiscountRuleKind.SPEND_THRESHOLD;
        this.name = Strings.requireText(v.name(), "Nome della regola");
        this.kind = v.kind();
        this.type = threshold ? v.type() : null;
        this.amount = threshold && v.type() != DiscountType.FREE_SHIPPING ? v.amount() : null;
        this.minSubtotal = threshold ? v.minSubtotal() : null;
        this.buyQuantity = threshold ? null : v.buyQuantity();
        this.payQuantity = threshold ? null : v.payQuantity();
        this.startsAt = v.startsAt();
        this.endsAt = v.endsAt();
        this.position = v.position();
        this.active = v.active();
        this.productIds.clear();
        this.productIds.addAll(v.productIds());
        this.categoryIds.clear();
        this.categoryIds.addAll(v.categoryIds());
    }

    private static void checkThreshold(Values v) {
        if (v.type() == null || v.minSubtotal() == null || v.minSubtotal().signum() <= 0) {
            throw new DomainValidationException("La regola sulla spesa vuole lo sconto e la spesa minima");
        }
        DiscountAmounts.check(v.type(), v.amount());
    }

    private static void checkBuyXPayY(Values v) {
        Integer buy = v.buyQuantity();
        Integer pay = v.payQuantity();
        if (buy == null || pay == null || pay < 1 || buy <= pay || buy > 100) {
            throw new DomainValidationException("Compri N paghi M: N maggiore di M, M almeno 1");
        }
    }

    public boolean isValidAt(Instant now) {
        return active && (startsAt == null || !now.isBefore(startsAt)) && (endsAt == null || now.isBefore(endsAt));
    }

    /** Vero se la regola vale per un prodotto di queste categorie. */
    public boolean covers(UUID productId, Set<UUID> productCategories) {
        if (productIds.isEmpty() && categoryIds.isEmpty()) {
            return true;
        }
        return productIds.contains(productId) || productCategories.stream().anyMatch(categoryIds::contains);
    }

    public Values values() {
        return new Values(
                name,
                kind,
                type,
                amount,
                minSubtotal,
                buyQuantity,
                payQuantity,
                Set.copyOf(productIds),
                Set.copyOf(categoryIds),
                startsAt,
                endsAt,
                position,
                active);
    }

    public String getName() {
        return name;
    }

    public DiscountRuleKind getKind() {
        return kind;
    }

    public @Nullable DiscountType getType() {
        return type;
    }

    public @Nullable BigDecimal getAmount() {
        return amount;
    }

    public @Nullable BigDecimal getMinSubtotal() {
        return minSubtotal;
    }

    public @Nullable Integer getBuyQuantity() {
        return buyQuantity;
    }

    public @Nullable Integer getPayQuantity() {
        return payQuantity;
    }

    public int getPosition() {
        return position;
    }
}
