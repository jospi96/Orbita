package it.orbita.workforce.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Da dove parte il saldo di ferie e permessi di una persona, e le sue eventuali regole diverse dal contratto. */
@Entity
@Table(name = "workforce_leave_account")
public class LeaveAccount extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    /** Primo giorno del mese da cui si maturano ore: prima vale il saldo iniziale. */
    @Column(name = "counted_from", nullable = false)
    private LocalDate countedFrom;

    @Column(name = "vacation_opening", nullable = false, precision = 7, scale = 2)
    private BigDecimal vacationOpening;

    @Column(name = "permit_opening", nullable = false, precision = 7, scale = 2)
    private BigDecimal permitOpening;

    /** Ore annue della persona; nullo = quelle del contratto nazionale, in proporzione al part-time. */
    @Column(name = "vacation_year", precision = 6, scale = 2)
    private @Nullable BigDecimal vacationYear;

    @Column(name = "permit_year", precision = 6, scale = 2)
    private @Nullable BigDecimal permitYear;

    protected LeaveAccount() {}

    public LeaveAccount(UUID employeeId) {
        this.employeeId = employeeId;
    }

    public void update(
            LocalDate from,
            BigDecimal vacation,
            BigDecimal permit,
            @Nullable BigDecimal vacationPerYear,
            @Nullable BigDecimal permitPerYear) {
        countedFrom = from.withDayOfMonth(1);
        vacationOpening = vacation;
        permitOpening = permit;
        vacationYear = vacationPerYear;
        permitYear = permitPerYear;
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public LocalDate getCountedFrom() {
        return countedFrom;
    }

    public BigDecimal getVacationOpening() {
        return vacationOpening;
    }

    public BigDecimal getPermitOpening() {
        return permitOpening;
    }

    public @Nullable BigDecimal getVacationYear() {
        return vacationYear;
    }

    public @Nullable BigDecimal getPermitYear() {
        return permitYear;
    }
}
