package it.orbita.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.exception.DomainValidationException;

/** Iscrizione di una persona a un fondo pensione; senza fondo il TFR resta in azienda. */
@Embeddable
public class PensionChoice {

    @Column(name = "pension_fund_id")
    private @Nullable UUID fundId;

    /** Primo mese versato. */
    @Column(name = "pension_from")
    private @Nullable LocalDate from;

    /** Ultimo mese versato; nullo se l'iscrizione continua. */
    @Column(name = "pension_until")
    private @Nullable LocalDate until;

    /** Iscritta dal silenzio-assenso, senza una sua scelta. */
    @Column(name = "pension_automatic", nullable = false)
    private boolean automatic;

    @Column(name = "pension_employee_percent", precision = 6, scale = 3)
    private @Nullable BigDecimal employeePercent;

    @Column(name = "pension_company_percent", precision = 6, scale = 3)
    private @Nullable BigDecimal companyPercent;

    @Column(name = "pension_severance_percent", precision = 6, scale = 3)
    private @Nullable BigDecimal severancePercent;

    public PensionChoice() {}

    /** Percentuali di dipendente, azienda e TFR. */
    public record Percents(BigDecimal employee, BigDecimal company, BigDecimal severance) {}

    public PensionChoice(UUID fundId, LocalDate from, @Nullable LocalDate until, boolean automatic, Percents percents) {
        if (until != null && until.isBefore(from)) {
            throw new DomainValidationException("La fine dei versamenti al fondo non può precedere l'inizio");
        }
        this.fundId = fundId;
        this.from = from.withDayOfMonth(1);
        this.until = until == null ? null : until.withDayOfMonth(1);
        this.automatic = automatic;
        employeePercent = percents.employee();
        companyPercent = percents.company();
        severancePercent = percents.severance();
    }

    public boolean covers(YearMonth month) {
        LocalDate day = month.atDay(1);
        return fundId != null && from != null && !from.isAfter(day) && (until == null || !until.isBefore(day));
    }

    public @Nullable UUID getFundId() {
        return fundId;
    }

    public @Nullable LocalDate getFrom() {
        return from;
    }

    public @Nullable LocalDate getUntil() {
        return until;
    }

    public boolean isAutomatic() {
        return automatic;
    }

    public Percents percents() {
        return new Percents(orZero(employeePercent), orZero(companyPercent), orZero(severancePercent));
    }

    private static BigDecimal orZero(@Nullable BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
