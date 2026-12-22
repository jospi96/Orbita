package it.orbita.consulting.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/** Lavoro finito in una fattura: una riga di commessa in un mese, o tutta la riga se e' a corpo. */
@Embeddable
public class InvoicedWork {

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "project_line_id", nullable = false)
    private UUID projectLineId;

    @Column(name = "month_on")
    private @Nullable LocalDate month;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal rate;

    protected InvoicedWork() {}

    public InvoicedWork(
            UUID projectId, UUID projectLineId, @Nullable LocalDate month, BigDecimal quantity, BigDecimal rate) {
        this.projectId = projectId;
        this.projectLineId = projectLineId;
        this.month = month;
        this.quantity = quantity;
        this.rate = rate;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public UUID getProjectLineId() {
        return projectLineId;
    }

    public @Nullable LocalDate getMonth() {
        return month;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getRate() {
        return rate;
    }
}
