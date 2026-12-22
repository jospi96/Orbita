package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.WorkUnit;
import it.orbita.consulting.util.Amounts;
import it.orbita.shared.util.Strings;

/** Riga di un'offerta: un consulente o un'attivita', con tariffa e quantita' prevista, IVA esclusa. */
@Embeddable
public class OfferLine {

    @Column(name = "employee_id")
    private @Nullable UUID employeeId;

    /** Nome al momento dell'offerta: il cliente rilegge quello che ha accettato. */
    @Column(name = "employee_name", length = 201)
    private @Nullable String employeeName;

    @Column(nullable = false, length = 300)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private WorkUnit unit;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal rate;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    protected OfferLine() {}

    public OfferLine(
            @Nullable UUID employeeId,
            @Nullable String employeeName,
            String description,
            WorkUnit unit,
            BigDecimal rate,
            BigDecimal quantity) {
        this.employeeId = employeeId;
        this.employeeName = employeeName;
        this.description = Strings.requireText(description, "Descrizione");
        this.unit = unit;
        this.rate = rate;
        this.quantity = quantity;
    }

    public BigDecimal total() {
        return Amounts.total(rate, quantity);
    }

    public @Nullable UUID getEmployeeId() {
        return employeeId;
    }

    public @Nullable String getEmployeeName() {
        return employeeName;
    }

    public String getDescription() {
        return description;
    }

    public WorkUnit getUnit() {
        return unit;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }
}
