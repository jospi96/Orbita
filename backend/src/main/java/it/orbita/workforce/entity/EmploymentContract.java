package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/**
 * Condizioni economiche di una persona in un periodo. Un cambio di stipendio e' un contratto nuovo:
 * cosi' resta lo storico. Gli importi mensili sono lordi e a tempo pieno.
 */
@Entity
@Table(name = "workforce_contract")
public class EmploymentContract extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    /** Ultimo giorno compreso; nullo = a tempo indeterminato. */
    @Column(name = "ends_on")
    private @Nullable LocalDate endsOn;

    @Column(name = "agreement_id")
    private @Nullable UUID agreementId;

    @Column(name = "level_code", length = 20)
    private @Nullable String level;

    @Column(name = "part_time_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal partTimePercent = new BigDecimal(100);

    @Column(name = "base_pay", nullable = false, precision = 10, scale = 2)
    private BigDecimal basePay = BigDecimal.ZERO;

    /** Totale degli scatti di anzianita' maturati. */
    @Column(name = "seniority_pay", nullable = false, precision = 10, scale = 2)
    private BigDecimal seniorityPay = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal superminimum = BigDecimal.ZERO;

    /** Costo di una giornata di un esterno; nullo per i dipendenti. */
    @Column(name = "daily_rate", precision = 10, scale = 2)
    private @Nullable BigDecimal dailyRate;

    /** Da quando conta l'anzianita'; nullo = dal primo contratto della persona. */
    @Column(name = "seniority_from")
    private @Nullable LocalDate seniorityFrom;

    protected EmploymentContract() {}

    public EmploymentContract(UUID employeeId) {
        this.employeeId = employeeId;
    }

    public void period(LocalDate from, @Nullable LocalDate to) {
        if (to != null && to.isBefore(from)) {
            throw new DomainValidationException("La fine del contratto non puo' precedere l'inizio");
        }
        startsOn = from;
        endsOn = to;
    }

    public void salary(
            UUID newAgreementId,
            String newLevel,
            BigDecimal newPartTimePercent,
            BigDecimal newBasePay,
            BigDecimal newSeniorityPay,
            BigDecimal newSuperminimum) {
        agreementId = newAgreementId;
        level = newLevel;
        partTimePercent = newPartTimePercent;
        basePay = newBasePay;
        seniorityPay = newSeniorityPay;
        superminimum = newSuperminimum;
        dailyRate = null;
    }

    public void dailyRate(BigDecimal rate) {
        agreementId = null;
        level = null;
        partTimePercent = new BigDecimal(100);
        basePay = BigDecimal.ZERO;
        seniorityPay = BigDecimal.ZERO;
        superminimum = BigDecimal.ZERO;
        seniorityFrom = null;
        dailyRate = rate;
    }

    public void countSeniorityFrom(@Nullable LocalDate day) {
        seniorityFrom = day;
    }

    public boolean isActiveOn(LocalDate day) {
        return !startsOn.isAfter(day) && (endsOn == null || !endsOn.isBefore(day));
    }

    public boolean overlaps(LocalDate from, @Nullable LocalDate to) {
        return (to == null || !startsOn.isAfter(to)) && (endsOn == null || !endsOn.isBefore(from));
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public @Nullable LocalDate getEndsOn() {
        return endsOn;
    }

    public @Nullable UUID getAgreementId() {
        return agreementId;
    }

    public @Nullable String getLevel() {
        return level;
    }

    public BigDecimal getPartTimePercent() {
        return partTimePercent;
    }

    public BigDecimal getBasePay() {
        return basePay;
    }

    public BigDecimal getSeniorityPay() {
        return seniorityPay;
    }

    public BigDecimal getSuperminimum() {
        return superminimum;
    }

    public @Nullable LocalDate getSeniorityFrom() {
        return seniorityFrom;
    }

    public @Nullable BigDecimal getDailyRate() {
        return dailyRate;
    }
}
