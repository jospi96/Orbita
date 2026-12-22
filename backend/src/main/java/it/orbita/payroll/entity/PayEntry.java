package it.orbita.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.payroll.model.PayItemUnit;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/** Voce di paga di una persona in un mese. */
@Entity
@Table(name = "payroll_entry")
public class PayEntry extends TenantScopedEntity {

    @Column(name = "employee_id", nullable = false, updatable = false)
    private UUID employeeId;

    /** Primo giorno del mese. */
    @Column(name = "month_on", nullable = false, updatable = false)
    private LocalDate month;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private PayItem item;

    @Column(length = 200)
    private @Nullable String note;

    /** Ore, per le voci a ore. */
    @Column(precision = 8, scale = 2)
    private @Nullable BigDecimal quantity;

    @Column(precision = 10, scale = 2)
    private @Nullable BigDecimal amount;

    /** Mese chiuso di cui questa voce e' il conguaglio. */
    @Column(name = "corrected_month", updatable = false)
    private @Nullable LocalDate correctedMonth;

    protected PayEntry() {}

    public PayEntry(UUID employeeId, LocalDate month) {
        this.employeeId = employeeId;
        this.month = month.withDayOfMonth(1);
    }

    public void update(
            PayItem newItem, @Nullable String newNote, @Nullable BigDecimal hours, @Nullable BigDecimal euros) {
        boolean hourly = newItem.getUnit() == PayItemUnit.HOURS;
        if ((hourly ? hours : euros) == null) {
            throw new DomainValidationException(hourly ? "Mancano le ore" : "Manca l'importo");
        }
        item = newItem;
        note = Strings.trimToNull(newNote);
        quantity = hourly ? hours : null;
        amount = hourly ? null : euros;
    }

    public void correct(LocalDate closedMonth) {
        correctedMonth = closedMonth;
    }

    public UUID getEmployeeId() {
        return employeeId;
    }

    public LocalDate getMonth() {
        return month;
    }

    public PayItem getItem() {
        return item;
    }

    public @Nullable String getNote() {
        return note;
    }

    public @Nullable BigDecimal getQuantity() {
        return quantity;
    }

    public @Nullable BigDecimal getAmount() {
        return amount;
    }
}
