package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.DiscountType;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Codice sconto che il cliente inserisce al checkout (uno per ordine). Importi in euro IVA inclusa;
 * il codice si salva in maiuscolo e si confronta senza badare alle maiuscole.
 */
@Entity
@Table(name = "shop_discount_code")
public class DiscountCode extends TenantScopedEntity {

    @Column(nullable = false, length = 50)
    private String code;

    @Column(length = 200)
    private @Nullable String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DiscountType type;

    /** Percentuale (1-100) o importo in euro; vuoto per la spedizione gratuita. */
    @Column(precision = 12, scale = 2)
    private @Nullable BigDecimal amount;

    @Column(name = "min_subtotal", precision = 12, scale = 2)
    private @Nullable BigDecimal minSubtotal;

    @Column(name = "starts_at")
    private @Nullable Instant startsAt;

    @Column(name = "ends_at")
    private @Nullable Instant endsAt;

    @Column(name = "max_uses")
    private @Nullable Integer maxUses;

    @Column(name = "max_uses_per_customer")
    private @Nullable Integer maxUsesPerCustomer;

    @Column(nullable = false)
    private boolean active = true;

    protected DiscountCode() {}

    public DiscountCode(Values values) {
        update(values);
    }

    /** Dati modificabili di un codice. */
    public record Values(
            String code,
            @Nullable String description,
            DiscountType type,
            @Nullable BigDecimal amount,
            @Nullable BigDecimal minSubtotal,
            @Nullable Instant startsAt,
            @Nullable Instant endsAt,
            @Nullable Integer maxUses,
            @Nullable Integer maxUsesPerCustomer,
            boolean active) {}

    public void update(Values v) {
        String normalized = Strings.requireText(v.code(), "Codice sconto").toUpperCase(Locale.ROOT);
        if (!normalized.matches("[A-Z0-9_-]{2,50}")) {
            throw new DomainValidationException("Il codice usa solo lettere, cifre, - e _ (da 2 a 50)");
        }
        DiscountAmounts.check(v.type(), v.amount());
        DiscountAmounts.checkWindow(v.startsAt(), v.endsAt());
        if ((v.maxUses() != null && v.maxUses() < 1)
                || (v.maxUsesPerCustomer() != null && v.maxUsesPerCustomer() < 1)) {
            throw new DomainValidationException("Gli utilizzi massimi partono da 1");
        }
        this.code = normalized;
        this.description = Strings.trimToNull(v.description());
        this.type = Objects.requireNonNull(v.type(), "type");
        this.amount = v.type() == DiscountType.FREE_SHIPPING ? null : v.amount();
        this.minSubtotal = v.minSubtotal();
        this.startsAt = v.startsAt();
        this.endsAt = v.endsAt();
        this.maxUses = v.maxUses();
        this.maxUsesPerCustomer = v.maxUsesPerCustomer();
        this.active = v.active();
    }

    public boolean isValidAt(Instant now) {
        return active && (startsAt == null || !now.isBefore(startsAt)) && (endsAt == null || now.isBefore(endsAt));
    }

    public Values values() {
        return new Values(
                code, description, type, amount, minSubtotal, startsAt, endsAt, maxUses, maxUsesPerCustomer, active);
    }

    public String getCode() {
        return code;
    }

    public DiscountType getType() {
        return type;
    }

    public @Nullable BigDecimal getAmount() {
        return amount;
    }

    public @Nullable BigDecimal getMinSubtotal() {
        return minSubtotal;
    }

    public @Nullable Integer getMaxUses() {
        return maxUses;
    }

    public @Nullable Integer getMaxUsesPerCustomer() {
        return maxUsesPerCustomer;
    }
}
