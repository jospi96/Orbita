package it.orbita.payroll.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Dati di una persona che servono solo al cedolino. */
@Entity
@Table(name = "payroll_profile")
public class PayProfile extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    /** Regione e comune in cui abita, per le addizionali. */
    @Column(length = 100)
    private @Nullable String region;

    @Column(length = 100)
    private @Nullable String town;

    /** Altri redditi dell'anno dichiarati dalla persona: contano per detrazioni e bonus. */
    @Column(name = "other_income", nullable = false, precision = 12, scale = 2)
    private BigDecimal otherIncome = BigDecimal.ZERO;

    /** Detrazioni per familiari e altre, all'anno. */
    @Column(name = "other_deductions", nullable = false, precision = 10, scale = 2)
    private BigDecimal otherDeductions = BigDecimal.ZERO;

    /** Falso se la persona ha chiesto di non ricevere bonus e somme esenti in busta. */
    @Column(nullable = false)
    private boolean bonuses = true;

    protected PayProfile() {}

    public PayProfile(UUID employeeId) {
        this.employeeId = employeeId;
    }

    public void update(
            @Nullable String newRegion,
            @Nullable String newTown,
            BigDecimal income,
            BigDecimal deductions,
            boolean wantsBonuses) {
        region = Strings.trimToNull(newRegion);
        town = Strings.trimToNull(newTown);
        otherIncome = income;
        otherDeductions = deductions;
        bonuses = wantsBonuses;
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public @Nullable String getRegion() {
        return region;
    }

    public @Nullable String getTown() {
        return town;
    }

    public BigDecimal getOtherIncome() {
        return otherIncome;
    }

    public BigDecimal getOtherDeductions() {
        return otherDeductions;
    }

    public boolean isBonuses() {
        return bonuses;
    }
}
