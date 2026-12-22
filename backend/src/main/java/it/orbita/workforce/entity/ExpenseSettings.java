package it.orbita.workforce.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.workforce.model.TripArea;

/** Regole dell'azienda per trasferte e note spese. */
@Entity
@Table(name = "workforce_expense_settings")
public class ExpenseSettings extends TenantScopedEntity {

    /** Rimborso per chilometro con l'auto propria; nullo = non previsto. */
    @Column(name = "mileage_rate", precision = 6, scale = 4)
    private @Nullable BigDecimal mileageRate;

    /** Indennita' per giorno di trasferta. */
    @Column(name = "allowance_italy", nullable = false, precision = 10, scale = 2)
    private BigDecimal allowanceItaly = BigDecimal.ZERO;

    @Column(name = "allowance_abroad", nullable = false, precision = 10, scale = 2)
    private BigDecimal allowanceAbroad = BigDecimal.ZERO;

    /** Parte dell'indennita' che non si tassa. */
    @Column(name = "exempt_italy", nullable = false, precision = 10, scale = 2)
    private BigDecimal exemptItaly = new BigDecimal("46.48");

    @Column(name = "exempt_abroad", nullable = false, precision = 10, scale = 2)
    private BigDecimal exemptAbroad = new BigDecimal("77.47");

    @Column(name = "receipts_required", nullable = false)
    private boolean receiptsRequired = true;

    public void update(
            @Nullable BigDecimal newMileageRate,
            BigDecimal newAllowanceItaly,
            BigDecimal newAllowanceAbroad,
            BigDecimal newExemptItaly,
            BigDecimal newExemptAbroad,
            boolean newReceiptsRequired) {
        mileageRate = newMileageRate;
        allowanceItaly = newAllowanceItaly;
        allowanceAbroad = newAllowanceAbroad;
        exemptItaly = newExemptItaly;
        exemptAbroad = newExemptAbroad;
        receiptsRequired = newReceiptsRequired;
    }

    /** Indennita' di un giorno. */
    public BigDecimal allowance(TripArea area) {
        return switch (area) {
            case NONE -> BigDecimal.ZERO;
            case SAME_TOWN, ITALY -> allowanceItaly;
            case ABROAD -> allowanceAbroad;
        };
    }

    /** Parte esente di un giorno, senza rimborsi di vitto e alloggio. */
    public BigDecimal exempt(TripArea area) {
        return switch (area) {
            case NONE, SAME_TOWN -> BigDecimal.ZERO;
            case ITALY -> exemptItaly;
            case ABROAD -> exemptAbroad;
        };
    }

    public @Nullable BigDecimal getMileageRate() {
        return mileageRate;
    }

    public BigDecimal getAllowanceItaly() {
        return allowanceItaly;
    }

    public BigDecimal getAllowanceAbroad() {
        return allowanceAbroad;
    }

    public BigDecimal getExemptItaly() {
        return exemptItaly;
    }

    public BigDecimal getExemptAbroad() {
        return exemptAbroad;
    }

    public boolean isReceiptsRequired() {
        return receiptsRequired;
    }
}
